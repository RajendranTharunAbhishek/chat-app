package uk.ac.wlv.simplechatapplication.ui;

import android.Manifest;
import android.app.Dialog;
import android.content.ContentProviderOperation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.ContactsContract;
import android.view.View;
import android.view.Window;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.UUID;

import uk.ac.wlv.simplechatapplication.R;
import uk.ac.wlv.simplechatapplication.model.ChatContact;
import uk.ac.wlv.simplechatapplication.utils.TopNotificationHelper;

public class AddContactDialog extends Dialog {

    public interface OnContactAddedListener {
        void onContactAdded(ChatContact contact);
    }

    private final OnContactAddedListener listener;
    private String selectedCountryCode = "+94";

    public AddContactDialog(@NonNull Context context, OnContactAddedListener listener) {
        super(context);
        this.listener = listener;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        setContentView(R.layout.dialog_add_contact);

        // Do not close when tapping outside the dialog
        setCancelable(false);
        setCanceledOnTouchOutside(false);

        if (getWindow() != null) {
            getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
            getWindow().setWindowAnimations(R.style.DialogAnimationSlideUp);
            int widthPx = (int) (363 * getContext().getResources().getDisplayMetrics().density);
            int heightPx = (int) (340 * getContext().getResources().getDisplayMetrics().density);
            getWindow().setLayout(widthPx, heightPx);
        }

        EditText etFirstName = findViewById(R.id.etFirstName);
        EditText etLastName = findViewById(R.id.etLastName);
        EditText etPhone = findViewById(R.id.etDialogPhoneNumber);
        TextView tvCountryCode = findViewById(R.id.tvCountryCode);

        if (tvCountryCode != null) {
            tvCountryCode.setOnClickListener(v -> {
                new CountryCodeSelectionDialog(getContext(), selectedCountryCode, (countryLabel, code) -> {
                    tvCountryCode.setText(countryLabel + " ▼");
                    selectedCountryCode = code;
                }).show();
            });
        }

        View btnDialogCancel = findViewById(R.id.btnDialogCancel);
        if (btnDialogCancel != null) {
            btnDialogCancel.setOnClickListener(v -> dismiss());
        }

        findViewById(R.id.btnDialogSave).setOnClickListener(v -> {
            String firstName = etFirstName.getText().toString().trim();
            String lastName = etLastName.getText().toString().trim();
            String rawPhone = etPhone.getText().toString().trim();

            if (firstName.isEmpty()) {
                etFirstName.setError("First name is required");
                return;
            }

            if (rawPhone.isEmpty()) {
                etPhone.setError("Phone number is required");
                return;
            }

            String fullName = lastName.isEmpty() ? firstName : firstName + " " + lastName;
            String fullPhone = rawPhone.startsWith("+") ? rawPhone : selectedCountryCode + " " + rawPhone;

            ChatContact contact = new ChatContact(
                    UUID.randomUUID().toString(),
                    fullName,
                    fullPhone,
                    "#FF5722",
                    "New contact added",
                    "Just now"
            );

            if (listener != null) {
                listener.onContactAdded(contact);
            }

            // Save to device native phone contacts list
            saveContactToPhone(getContext(), fullName, fullPhone);

            dismiss();
        });
    }

    private void saveContactToPhone(Context context, String name, String phoneNumber) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            try {
                ArrayList<ContentProviderOperation> ops = new ArrayList<>();
                int rawContactInsertIndex = ops.size();

                ops.add(ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, null)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, null)
                        .build());

                ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawContactInsertIndex)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, name)
                        .build());

                ops.add(ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, rawContactInsertIndex)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phoneNumber)
                        .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                        .build());

                context.getContentResolver().applyBatch(ContactsContract.AUTHORITY, ops);
                TopNotificationHelper.show(context, "Saved to Phone Contacts: " + name, R.drawable.ic_contacts);
            } catch (Exception e) {
                e.printStackTrace();
                launchNativeContactInsertIntent(context, name, phoneNumber);
            }
        } else {
            launchNativeContactInsertIntent(context, name, phoneNumber);
        }
    }

    private void launchNativeContactInsertIntent(Context context, String name, String phoneNumber) {
        try {
            Intent intent = new Intent(ContactsContract.Intents.Insert.ACTION);
            intent.setType(ContactsContract.RawContacts.CONTENT_TYPE);
            intent.putExtra(ContactsContract.Intents.Insert.NAME, name);
            intent.putExtra(ContactsContract.Intents.Insert.PHONE, phoneNumber);
            context.startActivity(intent);
        } catch (Exception e) {
            e.printStackTrace();
            TopNotificationHelper.show(context, "Saved: " + name, R.drawable.ic_contacts);
        }
    }
}
