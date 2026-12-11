package uk.ac.wlv.simplechatapplication.ui;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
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
import uk.ac.wlv.simplechatapplication.adapter.ContactsAdapter;
import uk.ac.wlv.simplechatapplication.model.ChatContact;
import uk.ac.wlv.simplechatapplication.utils.ChatRepository;
import uk.ac.wlv.simplechatapplication.utils.LocaleHelper;
import uk.ac.wlv.simplechatapplication.utils.TopNotificationHelper;

public class ContactsFragment extends Fragment implements ChatRepository.OnDataChangeListener {

    private ContactsAdapter adapter;
    private TextView tvLangCode;
    private EditText etSearchContacts;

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
        return inflater.inflate(R.layout.fragment_contacts, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        tvLangCode = view.findViewById(R.id.tvLangCode);
        etSearchContacts = view.findViewById(R.id.etSearchContacts);
        RecyclerView rvContacts = view.findViewById(R.id.rvContacts);
        View btnSelectFromContacts = view.findViewById(R.id.btnSelectFromContacts);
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
            AddContactDialog dialog = new AddContactDialog(requireContext(), contact -> {
                ChatRepository.getInstance().addContact(contact);
            });
            dialog.show();
        });

        btnSelectFromContacts.setOnClickListener(v -> {
            checkAndPickContact();
        });

        adapter = new ContactsAdapter(new ContactsAdapter.OnContactClickListener() {
            @Override
            public void onContactClick(ChatContact contact) {
                Intent intent = new Intent(requireContext(), ChatDetailActivity.class);
                intent.putExtra("contact", contact);
                startActivity(intent);
            }

            @Override
            public void onContactLongClick(ChatContact contact) {
                showDeleteContactDialog(contact);
            }
        });

        rvContacts.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvContacts.setAdapter(adapter);

        etSearchContacts.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterContacts(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        ChatRepository.getInstance().addListener(this);
        loadContacts();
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

                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).selectTab(0);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void loadContacts() {
        if (etSearchContacts != null && etSearchContacts.getText().length() > 0) {
            filterContacts(etSearchContacts.getText().toString());
        } else {
            adapter.setContacts(ChatRepository.getInstance().getContactsList());
        }
    }

    private void filterContacts(String query) {
        List<ChatContact> all = ChatRepository.getInstance().getContactsList();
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
        loadContacts();
    }

    private void updateHeaderTitleSize(View view) {
        if (view == null || getContext() == null) return;
        TextView tvHeaderTitle = view.findViewById(R.id.tvHeaderTitle);
        View btnSelectFromContacts = view.findViewById(R.id.btnSelectFromContacts);
        if (tvHeaderTitle != null) {
            try {
                android.graphics.Typeface kavoon = androidx.core.content.res.ResourcesCompat.getFont(requireContext(), R.font.kavoon);
                if (kavoon != null) {
                    tvHeaderTitle.setTypeface(kavoon, android.graphics.Typeface.BOLD);
                }
            } catch (Exception ignored) {}

            String lang = LocaleHelper.getLanguage(requireContext());
            if ("ta".equalsIgnoreCase(lang)) {
                tvHeaderTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 30f);
            } else {
                tvHeaderTitle.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 34f);
            }
        }
        if (btnSelectFromContacts instanceof TextView) {
            String lang = LocaleHelper.getLanguage(requireContext());
            if ("ta".equalsIgnoreCase(lang)) {
                ((TextView) btnSelectFromContacts).setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12f);
            } else {
                ((TextView) btnSelectFromContacts).setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f);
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
            getActivity().runOnUiThread(this::loadContacts);
        }
    }
}
