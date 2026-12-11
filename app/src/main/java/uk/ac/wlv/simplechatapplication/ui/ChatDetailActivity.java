package uk.ac.wlv.simplechatapplication.ui;

import android.Manifest;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import uk.ac.wlv.simplechatapplication.R;
import uk.ac.wlv.simplechatapplication.adapter.ChatMessageAdapter;
import uk.ac.wlv.simplechatapplication.model.ChatContact;
import uk.ac.wlv.simplechatapplication.model.ChatMessage;
import uk.ac.wlv.simplechatapplication.utils.ChatRepository;
import uk.ac.wlv.simplechatapplication.utils.ImageUtils;
import uk.ac.wlv.simplechatapplication.utils.LocaleHelper;
import uk.ac.wlv.simplechatapplication.utils.NetworkUtils;
import uk.ac.wlv.simplechatapplication.utils.TopNotificationHelper;

public class ChatDetailActivity extends AppCompatActivity implements ChatRepository.OnDataChangeListener {

    private ChatContact currentContact;
    private ChatMessageAdapter messageAdapter;
    private RecyclerView rvChatMessages;
    private EditText etChatMessage;
    private ImageView ivAttachedPreview;
    private View layoutImagePreview;
    private View layoutInputArea;

    private View layoutSelectionBar;
    private TextView tvSelectedCount;
    private ImageView btnCloseSelection;
    private ImageView btnSelectAll;
    private ImageView btnShareSelected;
    private View btnDeleteSelected;

    private List<ChatMessage> allMessages = new ArrayList<>();

    private final ChatRepository.OnPendingMessagesSentListener pendingSentListener = count -> {
        runOnUiThread(() -> {
            TopNotificationHelper.show(ChatDetailActivity.this, getString(R.string.msg_connection_restored), R.drawable.ic_double_check);
        });
    };

    private String currentPhotoPath;
    private Uri pendingImageUri;

    private final ActivityResultLauncher<String> cameraPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), isGranted -> {
                if (isGranted) {
                    launchCamera();
                } else {
                    TopNotificationHelper.show(this, getString(R.string.camera_permission_msg), R.drawable.ic_camera);
                }
            });

    private final ActivityResultLauncher<Uri> takePictureLauncher =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), success -> {
                if (success && currentPhotoPath != null) {
                    pendingImageUri = Uri.fromFile(new File(currentPhotoPath));
                    showAttachmentPreview(pendingImageUri);
                }
            });

    private final ActivityResultLauncher<String> galleryLauncher =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    pendingImageUri = uri;
                    showAttachmentPreview(pendingImageUri);
                }
            });

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.updateResources(newBase, LocaleHelper.getLanguage(newBase)));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat_detail);

        currentContact = (ChatContact) getIntent().getSerializableExtra("contact");
        if (currentContact == null) {
            finish();
            return;
        }

        initHeader();
        initChatViews();

        ChatRepository.getInstance().addListener(this);
        ChatRepository.getInstance().addPendingSentListener(pendingSentListener);
        loadMessages();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (NetworkUtils.isConnected(this)) {
            ChatRepository.getInstance().sendPendingMessages();
        }
        loadMessages();
    }

    private void initHeader() {
        ImageView btnBack = findViewById(R.id.btnBack);
        ImageView ivHeaderAvatar = findViewById(R.id.ivHeaderAvatar);
        TextView tvHeaderName = findViewById(R.id.tvHeaderName);

        tvHeaderName.setText(currentContact.getLocalizedName(this));
        ivHeaderAvatar.setImageResource(R.drawable.ic_user_avatar);

        btnBack.setOnClickListener(v -> {
            if (messageAdapter != null && messageAdapter.isSelectionMode()) {
                messageAdapter.clearSelection();
            } else {
                finish();
            }
        });
    }

    private void initChatViews() {
        rvChatMessages = findViewById(R.id.rvChatMessages);
        etChatMessage = findViewById(R.id.etChatMessage);
        ivAttachedPreview = findViewById(R.id.ivAttachedPreview);
        layoutImagePreview = findViewById(R.id.layoutImagePreview);
        layoutInputArea = findViewById(R.id.layoutInputArea);

        layoutSelectionBar = findViewById(R.id.layoutSelectionBar);
        tvSelectedCount = findViewById(R.id.tvSelectedCount);
        btnCloseSelection = findViewById(R.id.btnCloseSelection);
        btnSelectAll = findViewById(R.id.btnSelectAll);
        btnShareSelected = findViewById(R.id.btnShareSelected);
        btnDeleteSelected = findViewById(R.id.btnDeleteSelected);

        ImageView btnCamera = findViewById(R.id.btnCamera);
        ImageView btnGallery = findViewById(R.id.btnGallery);
        ImageView btnRemoveAttachment = findViewById(R.id.btnRemoveAttachment);
        View btnSendMessage = findViewById(R.id.btnSendMessage);

        messageAdapter = new ChatMessageAdapter();
        messageAdapter.setOnMessageClickListener((message, bubbleView) -> {
            showMessageOptionsDialog(message);
        });

        messageAdapter.setOnMessageSelectionListener(selectedCount -> {
            if (selectedCount > 0) {
                if (layoutSelectionBar != null) layoutSelectionBar.setVisibility(View.VISIBLE);
                if (tvSelectedCount != null) {
                    tvSelectedCount.setText(String.format(Locale.getDefault(), getString(R.string.selected_count), selectedCount));
                }
                if (btnShareSelected != null) {
                    btnShareSelected.setVisibility(View.VISIBLE);
                }
                if (layoutInputArea != null) layoutInputArea.setVisibility(View.GONE);
            } else {
                if (layoutSelectionBar != null) layoutSelectionBar.setVisibility(View.GONE);
                if (btnShareSelected != null) {
                    btnShareSelected.setVisibility(View.GONE);
                }
                if (layoutInputArea != null) layoutInputArea.setVisibility(View.VISIBLE);
            }
        });

        if (btnCloseSelection != null) {
            btnCloseSelection.setOnClickListener(v -> messageAdapter.clearSelection());
        }
        if (btnSelectAll != null) {
            btnSelectAll.setOnClickListener(v -> messageAdapter.selectAll());
        }
        if (btnShareSelected != null) {
            btnShareSelected.setOnClickListener(v -> {
                Set<String> selectedIds = messageAdapter.getSelectedMessageIds();
                if (!selectedIds.isEmpty()) {
                    List<ChatMessage> selectedList = new ArrayList<>();
                    for (ChatMessage msg : allMessages) {
                        if (selectedIds.contains(msg.getId())) {
                            selectedList.add(msg);
                        }
                    }
                    if (!selectedList.isEmpty()) {
                        shareMessages(selectedList);
                    }
                }
            });
        }
        if (btnDeleteSelected != null) {
            btnDeleteSelected.setOnClickListener(v -> confirmDeleteSelectedMessages());
        }

        rvChatMessages.setLayoutManager(new LinearLayoutManager(this));
        rvChatMessages.setAdapter(messageAdapter);

        btnCamera.setOnClickListener(v -> checkCameraPermissionAndLaunch());
        btnGallery.setOnClickListener(v -> galleryLauncher.launch("image/*"));
        if (btnRemoveAttachment != null) {
            btnRemoveAttachment.setOnClickListener(v -> clearAttachedImage());
        }
        btnSendMessage.setOnClickListener(v -> sendMessage());
    }

    private void checkCameraPermissionAndLaunch() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    private void launchCamera() {
        try {
            File photoFile = createImageFile();
            Uri photoURI = FileProvider.getUriForFile(this,
                    getApplicationContext().getPackageName() + ".fileprovider",
                    photoFile);
            takePictureLauncher.launch(photoURI);
        } catch (android.content.ActivityNotFoundException ex) {
            TopNotificationHelper.show(this, "No camera application found on device", R.drawable.ic_camera);
        } catch (Exception ex) {
            TopNotificationHelper.show(this, "Unable to open camera", R.drawable.ic_camera);
        }
    }

    private File createImageFile() throws IOException {
        String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
        String imageFileName = "JPEG_" + timeStamp + "_";
        File storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (storageDir == null || (!storageDir.exists() && !storageDir.mkdirs())) {
            storageDir = getCacheDir();
        }
        File image = File.createTempFile(imageFileName, ".jpg", storageDir);
        currentPhotoPath = image.getAbsolutePath();
        return image;
    }

    private void showAttachmentPreview(Uri uri) {
        if (layoutImagePreview != null && ivAttachedPreview != null) {
            layoutImagePreview.setVisibility(View.VISIBLE);
            ImageUtils.loadImageIntoView(ivAttachedPreview, uri != null ? uri.toString() : null, 300, 300);
        }
    }

    private void clearAttachedImage() {
        pendingImageUri = null;
        if (layoutImagePreview != null) {
            layoutImagePreview.setVisibility(View.GONE);
        }
    }

    private void sendMessage() {
        String text = etChatMessage.getText().toString().trim();
        if (text.isEmpty() && pendingImageUri == null) {
            return;
        }

        String msgId = "msg_" + System.currentTimeMillis();
        String imageUriStr = null;
        if (pendingImageUri != null) {
            // Save image permanently to internal storage on device
            imageUriStr = ImageUtils.saveImageLocally(this, pendingImageUri, msgId);
        }

        String timeStr = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date());

        boolean isOnline = NetworkUtils.isConnected(this);
        String status = isOnline ? ChatMessage.STATUS_SENT : ChatMessage.STATUS_PENDING;

        ChatMessage msg = new ChatMessage(
                msgId,
                currentContact.getId(),
                text,
                imageUriStr,
                timeStr,
                true,
                status
        );

        ChatRepository.getInstance().sendMessage(msg);
        etChatMessage.setText("");
        clearAttachedImage();

        if (!isOnline) {
            TopNotificationHelper.show(this, getString(R.string.msg_offline_queued), R.drawable.ic_pending_clock);
        }
    }

    private void loadMessages() {
        allMessages = ChatRepository.getInstance().getMessagesForChat(currentContact.getId());

        String initialHighlightId = getIntent() != null ? getIntent().getStringExtra("highlight_message_id") : null;
        String initialQuery = getIntent() != null ? getIntent().getStringExtra("search_query") : null;
        if (initialHighlightId != null) {
            getIntent().removeExtra("highlight_message_id");
            getIntent().removeExtra("search_query");
            messageAdapter.setMessages(new ArrayList<>(allMessages));
            messageAdapter.setHighlightedMessageId(initialHighlightId);
            if (initialQuery != null) {
                messageAdapter.setSearchQuery(initialQuery);
            }
            for (int i = 0; i < allMessages.size(); i++) {
                if (allMessages.get(i).getId().equals(initialHighlightId)) {
                    final int pos = i;
                    rvChatMessages.post(() -> rvChatMessages.scrollToPosition(pos));
                    break;
                }
            }
            return;
        }

        messageAdapter.setMessages(new ArrayList<>(allMessages));
        if (allMessages.size() > 0) {
            rvChatMessages.scrollToPosition(allMessages.size() - 1);
        }
    }

    public void updateLanguageViews() {
        LocaleHelper.setLocale(this, LocaleHelper.getLanguage(this));
        recreate();
        overridePendingTransition(0, 0);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        ChatRepository.getInstance().removeListener(this);
        ChatRepository.getInstance().removePendingSentListener(pendingSentListener);
    }

    @Override
    public void onDataChanged() {
        runOnUiThread(this::loadMessages);
    }

    private void showMessageOptionsDialog(ChatMessage message) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_message_options);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setWindowAnimations(R.style.DialogAnimationSlideUp);
            int widthPx = (int) (320 * getResources().getDisplayMetrics().density);
            dialog.getWindow().setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        View btnOptionView = dialog.findViewById(R.id.btnOptionView);
        View btnOptionEdit = dialog.findViewById(R.id.btnOptionEdit);
        View btnOptionShare = dialog.findViewById(R.id.btnOptionShare);
        View btnOptionDelete = dialog.findViewById(R.id.btnOptionDelete);
        View btnCancelOptions = dialog.findViewById(R.id.btnCancelOptions);

        btnOptionView.setOnClickListener(v -> {
            dialog.dismiss();
            showViewMessageDialog(message);
        });

        btnOptionEdit.setOnClickListener(v -> {
            dialog.dismiss();
            showEditMessageDialog(message);
        });

        if (btnOptionShare != null) {
            btnOptionShare.setOnClickListener(v -> {
                dialog.dismiss();
                shareMessage(message);
            });
        }

        btnOptionDelete.setOnClickListener(v -> {
            dialog.dismiss();
            confirmDeleteMessage(message);
        });

        if (btnCancelOptions != null) {
            btnCancelOptions.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private void showViewMessageDialog(ChatMessage message) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_view_message);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setWindowAnimations(R.style.DialogAnimationSlideUp);
            int widthPx = (int) (340 * getResources().getDisplayMetrics().density);
            dialog.getWindow().setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        ImageView ivLargeImage = dialog.findViewById(R.id.ivViewLargeImage);
        TextView tvMessageText = dialog.findViewById(R.id.tvViewMessageText);
        View scrollTextMessage = dialog.findViewById(R.id.scrollTextMessage);
        TextView tvTimestamp = dialog.findViewById(R.id.tvViewTimestamp);
        Button btnCopyText = dialog.findViewById(R.id.btnCopyText);
        Button btnCloseView = dialog.findViewById(R.id.btnCloseView);

        if (message.hasImage()) {
            ivLargeImage.setVisibility(View.VISIBLE);
            ImageUtils.loadImageIntoView(ivLargeImage, message.getImageUri(), 1200, 1200);
        } else {
            ivLargeImage.setVisibility(View.GONE);
        }

        if (message.hasText()) {
            scrollTextMessage.setVisibility(View.VISIBLE);
            tvMessageText.setText(message.getText());
            btnCopyText.setVisibility(View.VISIBLE);
            btnCopyText.setOnClickListener(v -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                ClipData clip = ClipData.newPlainText("Chat Message", message.getText());
                clipboard.setPrimaryClip(clip);
                TopNotificationHelper.show(this, getString(R.string.text_copied), R.drawable.ic_double_check);
            });
        } else {
            scrollTextMessage.setVisibility(View.GONE);
            btnCopyText.setVisibility(View.GONE);
        }

        tvTimestamp.setText(message.getTimestamp());

        btnCloseView.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void showEditMessageDialog(ChatMessage message) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_edit_message);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setWindowAnimations(R.style.DialogAnimationSlideUp);
            int widthPx = (int) (340 * getResources().getDisplayMetrics().density);
            dialog.getWindow().setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        EditText etEditMessageText = dialog.findViewById(R.id.etEditMessageText);
        Button btnCancelEdit = dialog.findViewById(R.id.btnCancelEdit);
        Button btnSaveEdit = dialog.findViewById(R.id.btnSaveEdit);

        if (message.hasText()) {
            etEditMessageText.setText(message.getText());
            etEditMessageText.setSelection(message.getText().length());
        }

        btnCancelEdit.setOnClickListener(v -> dialog.dismiss());

        btnSaveEdit.setOnClickListener(v -> {
            String updatedText = etEditMessageText.getText().toString().trim();
            if (updatedText.isEmpty() && !message.hasImage()) {
                etEditMessageText.setError(getString(R.string.enter_message));
                return;
            }

            ChatRepository.getInstance().editMessage(currentContact.getId(), message.getId(), updatedText);
            TopNotificationHelper.show(this, getString(R.string.message_updated), R.drawable.ic_edit);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void confirmDeleteMessage(ChatMessage message) {
        Dialog dialog = new Dialog(this);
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
            tvTitle.setText(getString(R.string.delete_message));
        }

        if (tvMessage != null) {
            tvMessage.setText(getString(R.string.delete_confirm_msg));
        }

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                ChatRepository.getInstance().deleteMessage(currentContact.getId(), message.getId());
                dialog.dismiss();
                TopNotificationHelper.show(this, getString(R.string.message_deleted), R.drawable.ic_delete);
            });
        }

        dialog.show();
    }

    private void confirmDeleteSelectedMessages() {
        Set<String> selectedIds = messageAdapter.getSelectedMessageIds();
        if (selectedIds.isEmpty()) return;

        int count = selectedIds.size();

        Dialog dialog = new Dialog(this);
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
            tvTitle.setText(getString(R.string.delete_selected_title));
        }

        if (tvMessage != null) {
            tvMessage.setText(String.format(Locale.getDefault(), getString(R.string.delete_selected_confirm), count));
        }

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                ChatRepository.getInstance().deleteMessages(currentContact.getId(), selectedIds);
                messageAdapter.clearSelection();
                dialog.dismiss();
                TopNotificationHelper.show(this, String.format(Locale.getDefault(), getString(R.string.messages_deleted_count), count), R.drawable.ic_delete);
            });
        }

        dialog.show();
    }

    /**
     * Shares an individual message via the standard Android "Share" Intent mechanism.
     */
    private void shareMessage(ChatMessage message) {
        if (message == null) return;
        shareMessages(Collections.singletonList(message));
    }

    /**
     * Shows dialog allowing upload or sharing of one or multiple messages to mainstream
     * online publishing and social platforms (Reddit, WordPress, Blogger.com, Facebook, LinkedIn),
     * general social platforms via system chooser, or via Email.
     */
    private void shareMessages(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) return;
        showUploadPlatformDialog(messages);
    }

    private void showUploadPlatformDialog(List<ChatMessage> messages) {
        if (messages == null || messages.isEmpty()) return;

        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_upload_platform);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            dialog.getWindow().setWindowAnimations(R.style.DialogAnimationSlideUp);
            int widthPx = (int) (340 * getResources().getDisplayMetrics().density);
            dialog.getWindow().setLayout(widthPx, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        String contactName = currentContact != null ? currentContact.getName() : "Contact";
        String title = buildShareTitle(messages, contactName);
        String body = buildShareBody(messages, contactName);
        ArrayList<Uri> imageUris = getSharableImageUris(messages);

        View btnReddit = dialog.findViewById(R.id.btnPlatformReddit);
        View btnWordPress = dialog.findViewById(R.id.btnPlatformWordPress);
        View btnBlogger = dialog.findViewById(R.id.btnPlatformBlogger);
        View btnFacebook = dialog.findViewById(R.id.btnPlatformFacebook);
        View btnLinkedIn = dialog.findViewById(R.id.btnPlatformLinkedIn);
        View btnChooser = dialog.findViewById(R.id.btnPlatformChooser);
        View btnEmail = dialog.findViewById(R.id.btnPlatformEmail);
        View btnCancel = dialog.findViewById(R.id.btnCancelUpload);

        if (btnReddit != null) {
            btnReddit.setOnClickListener(v -> {
                dialog.dismiss();
                uploadToReddit(title, body, imageUris);
                clearSelectionIfActive();
            });
        }

        if (btnWordPress != null) {
            btnWordPress.setOnClickListener(v -> {
                dialog.dismiss();
                uploadToWordPress(title, body, imageUris);
                clearSelectionIfActive();
            });
        }

        if (btnBlogger != null) {
            btnBlogger.setOnClickListener(v -> {
                dialog.dismiss();
                uploadToBlogger(title, body, imageUris);
                clearSelectionIfActive();
            });
        }

        if (btnFacebook != null) {
            btnFacebook.setOnClickListener(v -> {
                dialog.dismiss();
                uploadToFacebook(body, imageUris);
                clearSelectionIfActive();
            });
        }

        if (btnLinkedIn != null) {
            btnLinkedIn.setOnClickListener(v -> {
                dialog.dismiss();
                uploadToLinkedIn(body, imageUris);
                clearSelectionIfActive();
            });
        }

        if (btnChooser != null) {
            btnChooser.setOnClickListener(v -> {
                dialog.dismiss();
                openSystemShareChooser(messages, title, body, imageUris);
                clearSelectionIfActive();
            });
        }

        if (btnEmail != null) {
            btnEmail.setOnClickListener(v -> {
                dialog.dismiss();
                openEmailShare(messages, title, body, imageUris);
                clearSelectionIfActive();
            });
        }

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        dialog.show();
    }

    private String buildShareTitle(List<ChatMessage> messages, String contactName) {
        if (messages.size() == 1) {
            ChatMessage single = messages.get(0);
            String timeStr = single.getTimestamp() != null ? single.getTimestamp() : "";
            return "Chat Message - " + contactName + (!timeStr.isEmpty() ? " (" + timeStr + ")" : "");
        } else {
            return "Chat Conversation with " + contactName + " (" + messages.size() + " messages)";
        }
    }

    private String buildShareBody(List<ChatMessage> messages, String contactName) {
        StringBuilder body = new StringBuilder();
        if (messages.size() > 1) {
            body.append("Chat Conversation with ").append(contactName).append("\n");
            body.append("Total Messages: ").append(messages.size()).append("\n");
            body.append("----------------------------------------\n\n");
        }

        for (ChatMessage msg : messages) {
            String sender = msg.isSentByMe() ? getString(R.string.you) : contactName;
            String timeStr = msg.getTimestamp() != null && !msg.getTimestamp().isEmpty() ? "[" + msg.getTimestamp() + "] " : "";

            if (messages.size() > 1) {
                body.append(timeStr).append(sender).append(":\n");
            }

            if (msg.hasText()) {
                body.append(msg.getText()).append("\n");
            }
            if (msg.hasImage()) {
                body.append("[Image attached]\n");
            }
            if (messages.size() > 1) {
                body.append("\n");
            }
        }

        if (messages.size() > 1) {
            body.append("----------------------------------------\n");
            body.append("Shared from Simple Chat Application\n");
        }

        return body.toString().trim();
    }

    private ArrayList<Uri> getSharableImageUris(List<ChatMessage> messages) {
        ArrayList<Uri> sharableImageUris = new ArrayList<>();
        for (ChatMessage msg : messages) {
            if (msg.hasImage()) {
                Uri sharableUri = prepareSharableImageUri(msg.getImageUri(), msg.getId());
                if (sharableUri != null) {
                    sharableImageUris.add(sharableUri);
                }
            }
        }
        return sharableImageUris;
    }

    private void clearSelectionIfActive() {
        if (messageAdapter != null && messageAdapter.isSelectionMode()) {
            messageAdapter.clearSelection();
        }
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            ClipData clip = ClipData.newPlainText(label, text);
            clipboard.setPrimaryClip(clip);
        }
    }

    private void uploadToReddit(String title, String body, ArrayList<Uri> imageUris) {
        copyToClipboard("Reddit Post", body);
        String url = "https://www.reddit.com/submit?title=" + Uri.encode(title) + "&text=" + Uri.encode(body);
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        try {
            startActivity(intent);
            TopNotificationHelper.show(this, String.format(getString(R.string.opening_platform), "Reddit"), R.drawable.ic_platform_reddit);
        } catch (ActivityNotFoundException e) {
            openSystemShareChooserInternal(title, body, imageUris, "Reddit");
        }
    }

    private void uploadToWordPress(String title, String body, ArrayList<Uri> imageUris) {
        copyToClipboard("WordPress Post", body);
        String url = "https://wordpress.com/post?title=" + Uri.encode(title) + "&content=" + Uri.encode(body);
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        try {
            startActivity(intent);
            TopNotificationHelper.show(this, String.format(getString(R.string.opening_platform), "WordPress"), R.drawable.ic_platform_wordpress);
        } catch (ActivityNotFoundException e) {
            openSystemShareChooserInternal(title, body, imageUris, "WordPress");
        }
    }

    private void uploadToBlogger(String title, String body, ArrayList<Uri> imageUris) {
        copyToClipboard("Blogger Post", body);
        TopNotificationHelper.show(this, getString(R.string.content_copied_for_blogger), R.drawable.ic_platform_blogger);
        String url = "https://www.blogger.com";
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            openSystemShareChooserInternal(title, body, imageUris, "Blogger");
        }
    }

    private void uploadToFacebook(String body, ArrayList<Uri> imageUris) {
        copyToClipboard("Facebook Post", body);
        Intent fbIntent = new Intent(Intent.ACTION_SEND);
        fbIntent.setPackage("com.facebook.katana");
        fbIntent.setType("text/plain");
        fbIntent.putExtra(Intent.EXTRA_TEXT, body);
        if (!imageUris.isEmpty()) {
            fbIntent.setType("image/*");
            fbIntent.putExtra(Intent.EXTRA_STREAM, imageUris.get(0));
            fbIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }

        try {
            startActivity(fbIntent);
            TopNotificationHelper.show(this, String.format(getString(R.string.opening_platform), "Facebook"), R.drawable.ic_platform_facebook);
        } catch (Exception e) {
            String url = "https://www.facebook.com/sharer/sharer.php?quote=" + Uri.encode(body);
            Intent webIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            try {
                startActivity(webIntent);
                TopNotificationHelper.show(this, String.format(getString(R.string.opening_platform), "Facebook"), R.drawable.ic_platform_facebook);
            } catch (Exception ex) {
                openSystemShareChooserInternal("Facebook Post", body, imageUris, "Facebook");
            }
        }
    }

    private void uploadToLinkedIn(String body, ArrayList<Uri> imageUris) {
        copyToClipboard("LinkedIn Post", body);
        Intent liIntent = new Intent(Intent.ACTION_SEND);
        liIntent.setPackage("com.linkedin.android");
        liIntent.setType("text/plain");
        liIntent.putExtra(Intent.EXTRA_TEXT, body);
        if (!imageUris.isEmpty()) {
            liIntent.setType("image/*");
            liIntent.putExtra(Intent.EXTRA_STREAM, imageUris.get(0));
            liIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }

        try {
            startActivity(liIntent);
            TopNotificationHelper.show(this, String.format(getString(R.string.opening_platform), "LinkedIn"), R.drawable.ic_platform_linkedin);
        } catch (Exception e) {
            String url = "https://www.linkedin.com/feed/?shareActive=true&text=" + Uri.encode(body);
            Intent webIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            try {
                startActivity(webIntent);
                TopNotificationHelper.show(this, String.format(getString(R.string.opening_platform), "LinkedIn"), R.drawable.ic_platform_linkedin);
            } catch (Exception ex) {
                openSystemShareChooserInternal("LinkedIn Post", body, imageUris, "LinkedIn");
            }
        }
    }

    private void openEmailShare(List<ChatMessage> messages, String subject, String body, ArrayList<Uri> imageUris) {
        Intent emailIntent;
        if (imageUris.size() > 1) {
            emailIntent = new Intent(Intent.ACTION_SEND_MULTIPLE);
            emailIntent.setType("message/rfc822");
            emailIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, imageUris);
            ClipData clipData = ClipData.newRawUri("Email Attachments", imageUris.get(0));
            for (int i = 1; i < imageUris.size(); i++) {
                clipData.addItem(new ClipData.Item(imageUris.get(i)));
            }
            emailIntent.setClipData(clipData);
        } else if (imageUris.size() == 1) {
            emailIntent = new Intent(Intent.ACTION_SEND);
            emailIntent.setType("message/rfc822");
            emailIntent.putExtra(Intent.EXTRA_STREAM, imageUris.get(0));
            emailIntent.setClipData(ClipData.newRawUri("Email Attachment", imageUris.get(0)));
        } else {
            emailIntent = new Intent(Intent.ACTION_SEND);
            emailIntent.setType("message/rfc822");
        }

        emailIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        emailIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
        emailIntent.putExtra(Intent.EXTRA_TEXT, body);

        try {
            startActivity(Intent.createChooser(emailIntent, getString(R.string.share_via_email)));
        } catch (ActivityNotFoundException e) {
            openSystemShareChooser(messages, subject, body, imageUris);
        }
    }

    private void openSystemShareChooser(List<ChatMessage> messages, String subject, String body, ArrayList<Uri> imageUris) {
        Intent shareIntent;
        if (imageUris.size() > 1) {
            shareIntent = new Intent(Intent.ACTION_SEND_MULTIPLE);
            shareIntent.setType("image/*");
            shareIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, imageUris);
            ClipData clipData = ClipData.newRawUri("Shared Images", imageUris.get(0));
            for (int i = 1; i < imageUris.size(); i++) {
                clipData.addItem(new ClipData.Item(imageUris.get(i)));
            }
            shareIntent.setClipData(clipData);
        } else if (imageUris.size() == 1) {
            shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("image/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, imageUris.get(0));
            shareIntent.setClipData(ClipData.newRawUri("Shared Image", imageUris.get(0)));
        } else {
            shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/plain");
        }

        shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
        shareIntent.putExtra(Intent.EXTRA_TEXT, body);

        String chooserTitle = messages.size() > 1 ? getString(R.string.share_messages_title) : getString(R.string.share_dialog_title);
        try {
            startActivity(Intent.createChooser(shareIntent, chooserTitle));
        } catch (ActivityNotFoundException e) {
            TopNotificationHelper.show(this, getString(R.string.no_app_to_share), R.drawable.ic_share);
        }
    }

    private void openSystemShareChooserInternal(String subject, String body, ArrayList<Uri> imageUris, String platformName) {
        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_SUBJECT, subject);
        shareIntent.putExtra(Intent.EXTRA_TEXT, body);
        if (!imageUris.isEmpty()) {
            shareIntent.setType("image/*");
            shareIntent.putExtra(Intent.EXTRA_STREAM, imageUris.get(0));
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        }
        try {
            startActivity(Intent.createChooser(shareIntent, "Share to " + platformName));
        } catch (ActivityNotFoundException e) {
            TopNotificationHelper.show(this, getString(R.string.no_app_to_share), R.drawable.ic_share);
        }
    }

    private Uri prepareSharableImageUri(String imageUriStr, String identifier) {
        if (imageUriStr == null || imageUriStr.trim().isEmpty()) {
            return null;
        }

        Uri directShareUri = ImageUtils.getSharableFileProviderUri(this, imageUriStr);
        if (directShareUri != null) {
            return directShareUri;
        }

        try {
            Uri parsedUri = Uri.parse(imageUriStr);
            File sharedDir = new File(getCacheDir(), "shared");
            if (!sharedDir.exists()) {
                sharedDir.mkdirs();
            }
            String safeId = identifier != null ? identifier.replaceAll("[^a-zA-Z0-9_-]", "") : "img";
            File destFile = new File(sharedDir, "shared_msg_" + safeId + ".jpg");

            try (InputStream in = ImageUtils.openInputStream(this, parsedUri);
                 OutputStream out = new FileOutputStream(destFile)) {
                if (in != null) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = in.read(buffer)) != -1) {
                        out.write(buffer, 0, bytesRead);
                    }
                    out.flush();
                }
            }

            if (destFile.exists() && destFile.length() > 0) {
                return FileProvider.getUriForFile(this,
                        getApplicationContext().getPackageName() + ".fileprovider",
                        destFile);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        // Fallback: If it's already a file on local storage
        try {
            Uri parsedUri = Uri.parse(imageUriStr);
            if ("file".equalsIgnoreCase(parsedUri.getScheme()) && parsedUri.getPath() != null) {
                File file = new File(parsedUri.getPath());
                if (file.exists()) {
                    return FileProvider.getUriForFile(this,
                            getApplicationContext().getPackageName() + ".fileprovider",
                            file);
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }

        return null;
    }

    @Override
    public void onBackPressed() {
        if (messageAdapter != null && messageAdapter.isSelectionMode()) {
            messageAdapter.clearSelection();
            return;
        }
        super.onBackPressed();
    }
}
