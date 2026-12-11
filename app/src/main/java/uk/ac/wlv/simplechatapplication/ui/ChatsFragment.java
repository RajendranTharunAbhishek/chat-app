package uk.ac.wlv.simplechatapplication.ui;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import uk.ac.wlv.simplechatapplication.MainActivity;
import uk.ac.wlv.simplechatapplication.R;
import uk.ac.wlv.simplechatapplication.adapter.ChatsAdapter;
import uk.ac.wlv.simplechatapplication.model.ChatContact;
import uk.ac.wlv.simplechatapplication.model.ChatMessage;
import uk.ac.wlv.simplechatapplication.utils.ChatRepository;
import uk.ac.wlv.simplechatapplication.utils.LocaleHelper;
import uk.ac.wlv.simplechatapplication.utils.TopNotificationHelper;

public class ChatsFragment extends Fragment implements ChatRepository.OnDataChangeListener {

    private ChatsAdapter adapter;
    private TextView tvLangCode;
    private EditText etSearchChats;
    private EditText etSearchMessages;
    private TextView tvMsgMatchCounter;
    private ImageView btnClearMessageSearch;
    private View layoutSearchModeToggle;
    private TextView btnModeFirst;
    private TextView btnModeList;
    private boolean isFirstMatchMode = false;
    private boolean isClearingOtherSearch = false;

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    launchContactPicker();
                } else {
                    TopNotificationHelper.show(getActivity(), getString(R.string.contact_permission_msg), R.drawable.ic_contacts);
                }
            });

    private final ActivityResultLauncher<Intent> contactPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                    Uri contactData = result.getData().getData();
                    if (contactData != null) {
                        extractContactFromUri(contactData);
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_chats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvLangCode = view.findViewById(R.id.tvLangCode);
        etSearchChats = view.findViewById(R.id.etSearchChats);
        etSearchMessages = view.findViewById(R.id.etSearchMessages);
        tvMsgMatchCounter = view.findViewById(R.id.tvMsgMatchCounter);
        btnClearMessageSearch = view.findViewById(R.id.btnClearMessageSearch);
        layoutSearchModeToggle = view.findViewById(R.id.layoutSearchModeToggle);
        btnModeFirst = view.findViewById(R.id.btnModeFirst);
        btnModeList = view.findViewById(R.id.btnModeList);

        RecyclerView rvChats = view.findViewById(R.id.rvChats);
        View btnLanguageToggle = view.findViewById(R.id.btnLanguageToggle);
        View btnAddContact = view.findViewById(R.id.btnAddContact);

        tvLangCode.setText(LocaleHelper.getLanguageCodeDisplay(requireContext()));
        updateHeaderTitleSize(view);

        btnLanguageToggle.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showLanguageSelectionDialog();
            }
        });

        btnAddContact.setOnClickListener(v -> {
            AddContactDialog addDialog = new AddContactDialog(requireContext(), contact -> {
                ChatRepository.getInstance().addContact(contact);
            });
            addDialog.show();
        });

        adapter = new ChatsAdapter(new ChatsAdapter.OnChatClickListener() {
            @Override
            public void onChatClick(ChatContact contact) {
                Intent intent = new Intent(requireContext(), ChatDetailActivity.class);
                intent.putExtra("contact", contact);
                startActivity(intent);
            }

            @Override
            public void onMessageSearchResultClick(ChatContact contact, ChatMessage message, String query) {
                Intent intent = new Intent(requireContext(), ChatDetailActivity.class);
                intent.putExtra("contact", contact);
                intent.putExtra("highlight_message_id", message.getId());
                intent.putExtra("search_query", query);
                startActivity(intent);
            }

            @Override
            public void onChatLongClick(ChatContact contact) {
                showDeleteContactDialog(contact);
            }
        });

        rvChats.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvChats.setAdapter(adapter);

        if (btnClearMessageSearch != null) {
            btnClearMessageSearch.setOnClickListener(v -> {
                if (etSearchMessages != null) {
                    etSearchMessages.setText("");
                }
            });
        }

        // Search mode selection listeners
        if (btnModeFirst != null) {
            btnModeFirst.setOnClickListener(v -> {
                if (!isFirstMatchMode) {
                    isFirstMatchMode = true;
                    updateSearchModeToggleUI();
                    if (etSearchMessages != null && etSearchMessages.getText().length() > 0) {
                        performMessageSearch(etSearchMessages.getText().toString().trim());
                    }
                }
            });
        }

        if (btnModeList != null) {
            btnModeList.setOnClickListener(v -> {
                if (isFirstMatchMode) {
                    isFirstMatchMode = false;
                    updateSearchModeToggleUI();
                    if (etSearchMessages != null && etSearchMessages.getText().length() > 0) {
                        performMessageSearch(etSearchMessages.getText().toString().trim());
                    }
                }
            });
        }

        // Contact / Chats search listener
        etSearchChats.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (isClearingOtherSearch) return;
                if (s.length() > 0 && etSearchMessages != null && etSearchMessages.getText().length() > 0) {
                    isClearingOtherSearch = true;
                    etSearchMessages.setText("");
                    if (tvMsgMatchCounter != null) tvMsgMatchCounter.setVisibility(View.GONE);
                    if (btnClearMessageSearch != null) btnClearMessageSearch.setVisibility(View.GONE);
                    if (layoutSearchModeToggle != null) layoutSearchModeToggle.setVisibility(View.GONE);
                    isClearingOtherSearch = false;
                }
                filterChats(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        // Messages search listener (inside chat message search behavior)
        if (etSearchMessages != null) {
            etSearchMessages.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (isClearingOtherSearch) return;
                    if (s.length() > 0 && etSearchChats != null && etSearchChats.getText().length() > 0) {
                        isClearingOtherSearch = true;
                        etSearchChats.setText("");
                        isClearingOtherSearch = false;
                    }
                    performMessageSearch(s.toString().trim());
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        ChatRepository.getInstance().addListener(this);
        loadChats();
    }

    private void updateSearchModeToggleUI() {
        if (btnModeFirst == null || btnModeList == null) return;
        if (isFirstMatchMode) {
            btnModeFirst.setBackgroundResource(R.drawable.bg_mode_selected);
            btnModeFirst.setTextColor(Color.WHITE);
            btnModeFirst.setTypeface(null, Typeface.BOLD);

            btnModeList.setBackgroundResource(R.drawable.bg_mode_unselected);
            btnModeList.setTextColor(Color.parseColor("#333333"));
            btnModeList.setTypeface(null, Typeface.NORMAL);
        } else {
            btnModeList.setBackgroundResource(R.drawable.bg_mode_selected);
            btnModeList.setTextColor(Color.WHITE);
            btnModeList.setTypeface(null, Typeface.BOLD);

            btnModeFirst.setBackgroundResource(R.drawable.bg_mode_unselected);
            btnModeFirst.setTextColor(Color.parseColor("#333333"));
            btnModeFirst.setTypeface(null, Typeface.NORMAL);
        }
    }

    private void performMessageSearch(String query) {
        if (query.isEmpty()) {
            if (tvMsgMatchCounter != null) {
                tvMsgMatchCounter.setVisibility(View.GONE);
            }
            if (btnClearMessageSearch != null) {
                btnClearMessageSearch.setVisibility(View.GONE);
            }
            if (layoutSearchModeToggle != null) {
                layoutSearchModeToggle.setVisibility(View.GONE);
            }
            adapter.clearMessageSearch();
            loadChats();
            return;
        }

        if (btnClearMessageSearch != null) {
            btnClearMessageSearch.setVisibility(View.VISIBLE);
        }
        if (layoutSearchModeToggle != null) {
            layoutSearchModeToggle.setVisibility(View.VISIBLE);
        }

        List<ChatMessage> matched = ChatRepository.getInstance().searchAllMessages(query);
        List<ChatsAdapter.MessageSearchResultItem> allResults = new ArrayList<>();
        for (ChatMessage msg : matched) {
            ChatContact contact = ChatRepository.getInstance().getContactById(msg.getChatId());
            if (contact == null) {
                contact = new ChatContact(msg.getChatId(), "Contact", "", "#4CAF50", "", "");
            }
            allResults.add(new ChatsAdapter.MessageSearchResultItem(contact, msg));
        }

        List<ChatsAdapter.MessageSearchResultItem> displayedResults = new ArrayList<>();
        if (!allResults.isEmpty()) {
            if (isFirstMatchMode) {
                // Display ONLY the first matching message
                displayedResults.add(allResults.get(0));
            } else {
                // Display the list of all matching messages
                displayedResults.addAll(allResults);
            }
        }

        adapter.setMessageSearchResults(displayedResults, query);

        if (tvMsgMatchCounter != null) {
            tvMsgMatchCounter.setVisibility(View.VISIBLE);
            if (allResults.isEmpty()) {
                tvMsgMatchCounter.setText(getString(R.string.no_matches_found));
            } else if (isFirstMatchMode) {
                if (allResults.size() == 1) {
                    tvMsgMatchCounter.setText(getString(R.string.single_match));
                } else {
                    tvMsgMatchCounter.setText(String.format(Locale.getDefault(), getString(R.string.match_count), 1, allResults.size()));
                }
            } else {
                if (allResults.size() == 1) {
                    tvMsgMatchCounter.setText(getString(R.string.single_match));
                } else {
                    tvMsgMatchCounter.setText(String.format(Locale.getDefault(), getString(R.string.matches_found), allResults.size()));
                }
            }
        }
    }

    private void showDeleteContactDialog(ChatContact contact) {
        if (contact == null || getContext() == null) return;
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_delete_confirm);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setWindowAnimations(R.style.DialogAnimationSlideUp);
            int widthPx = (int) (320 * getResources().getDisplayMetrics().density);
            dialog.getWindow().setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        TextView tvTitle = dialog.findViewById(R.id.tvDeleteDialogTitle);
        TextView tvMessage = dialog.findViewById(R.id.tvConfirmMessage);
        View btnCancel = dialog.findViewById(R.id.btnCancelDelete);
        View btnConfirm = dialog.findViewById(R.id.btnConfirmDelete);

        if (tvTitle != null) {
            tvTitle.setText(R.string.delete_contact);
        }

        if (tvMessage != null) {
            tvMessage.setText(String.format(Locale.getDefault(), getString(R.string.delete_contact_confirm), contact.getLocalizedName(requireContext())));
        }

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                ChatRepository.getInstance().deleteContact(contact.getId());
                deleteDeviceNativeContact(contact.getName());
                dialog.dismiss();
                TopNotificationHelper.show(getActivity(), getString(R.string.contact_deleted), R.drawable.ic_delete);
            });
        }

        dialog.show();
    }

    private void deleteDeviceNativeContact(String name) {
        if (getContext() == null || name == null || name.trim().isEmpty()) return;
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            try {
                requireContext().getContentResolver().delete(
                        ContactsContract.RawContacts.CONTENT_URI,
                        ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY + " = ?",
                        new String[]{name}
                );
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    private void checkAndPickContact() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            launchContactPicker();
        } else {
            requestPermissionLauncher.launch(Manifest.permission.READ_CONTACTS);
        }
    }

    private void launchContactPicker() {
        Intent intent = new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI);
        contactPickerLauncher.launch(intent);
    }

    private void extractContactFromUri(Uri contactUri) {
        try (Cursor cursor = requireContext().getContentResolver().query(contactUri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME);
                int numberIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER);

                String name = nameIdx != -1 ? cursor.getString(nameIdx) : "Contact";
                String number = numberIdx != -1 ? cursor.getString(numberIdx) : "";

                if (name == null || name.trim().isEmpty()) {
                    name = !number.isEmpty() ? number : "Contact";
                }

                ChatContact contact = new ChatContact(
                        UUID.randomUUID().toString(),
                        name,
                        number,
                        "#4CAF50",
                        getString(R.string.mock_last_message),
                        "Just now"
                );
                ChatRepository.getInstance().addContact(contact);
                TopNotificationHelper.show(getActivity(), "Added contact: " + name, R.drawable.ic_contacts);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadChats() {
        if (etSearchMessages != null && etSearchMessages.getText().length() > 0) {
            performMessageSearch(etSearchMessages.getText().toString().trim());
        } else if (etSearchChats != null && etSearchChats.getText().length() > 0) {
            filterChats(etSearchChats.getText().toString());
        } else {
            adapter.setContacts(ChatRepository.getInstance().getRecentChatsList());
        }
    }

    private void filterChats(String query) {
        List<ChatContact> all = ChatRepository.getInstance().getRecentChatsList();
        if (query.trim().isEmpty()) {
            adapter.setContacts(all);
            return;
        }
        List<ChatContact> filtered = new ArrayList<>();
        for (ChatContact c : all) {
            if (c.getName().toLowerCase().contains(query.toLowerCase()) ||
                c.getPhoneNumber().contains(query)) {
                filtered.add(c);
            }
        }
        adapter.setContacts(filtered);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (tvLangCode != null && getContext() != null) {
            tvLangCode.setText(LocaleHelper.getLanguageCodeDisplay(requireContext()));
        }
        updateHeaderTitleSize(getView());
        loadChats();
    }

    private void updateHeaderTitleSize(View view) {
        if (view == null || getContext() == null) return;
        TextView tvHeaderTitle = view.findViewById(R.id.tvHeaderTitle);
        if (tvHeaderTitle != null) {
            try {
                android.graphics.Typeface kavoon = androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.kavoon);
                if (kavoon != null) {
                    tvHeaderTitle.setTypeface(kavoon, android.graphics.Typeface.BOLD);
                }
            } catch (Exception ignored) {}

            String lang = LocaleHelper.getLanguage(requireContext());
            float density = getResources().getDisplayMetrics().density;
            int padV = (int) (8 * density);
            if ("ta".equalsIgnoreCase(lang)) {
                tvHeaderTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 24f);
                int padH = (int) (10 * density);
                tvHeaderTitle.setPadding(padH, padV, padH, padV);
            } else {
                tvHeaderTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 34f);
                int padH = (int) (24 * density);
                tvHeaderTitle.setPadding(padH, padV, padH, padV);
            }
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        ChatRepository.getInstance().removeListener(this);
    }

    @Override
    public void onDataChanged() {
        if (getActivity() != null) {
            getActivity().runOnUiThread(this::loadChats);
        }
    }
}
