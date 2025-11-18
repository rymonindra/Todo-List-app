package com.example.todo.fragments;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.todo.R;
import com.example.todo.profile.ProfileStore;
import com.google.android.material.imageview.ShapeableImageView;

public class ProfileFragment extends Fragment {

    private EditText etName;
    private ShapeableImageView ivAvatar;
    private Uri selectedPhoto;
    private ProfileStore store;

    private final ActivityResultLauncher<String[]> pickImage =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) {
                    // Persist read permission to survive reboots
                    final int takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
                    try {
                        requireContext().getContentResolver().takePersistableUriPermission(uri, takeFlags);
                    } catch (Exception ignore) {}
                    selectedPhoto = uri;
                    ivAvatar.setImageURI(uri);
                }
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View v = inflater.inflate(R.layout.fragment_profile, container, false);
        store = new ProfileStore(requireContext());

        etName = v.findViewById(R.id.etName);
        ivAvatar = v.findViewById(R.id.ivAvatar);
        ImageButton btnChange = v.findViewById(R.id.btnChangePhoto);
        Button btnSave = v.findViewById(R.id.btnSave);
        Button btnRemove = v.findViewById(R.id.btnRemovePhoto);

        etName.setText(store.getName());
        Uri saved = store.getPhotoUri();
        if (saved != null) {
            selectedPhoto = saved;
            ivAvatar.setImageURI(saved);
        }

        btnChange.setOnClickListener(x -> pickImage.launch(new String[]{"image/*"}));
        btnRemove.setOnClickListener(x -> {
            selectedPhoto = null;
            ivAvatar.setImageResource(android.R.drawable.sym_def_app_icon);
        });
        btnSave.setOnClickListener(x -> {
            String name = etName.getText() == null ? "" : etName.getText().toString().trim();
            if (name.isEmpty()) { Toast.makeText(requireContext(), "Enter a name", Toast.LENGTH_SHORT).show(); return; }
            store.setName(name);
            store.setPhotoUri(selectedPhoto);
            Toast.makeText(requireContext(), "Saved", Toast.LENGTH_SHORT).show();
        });

        return v;
    }
}