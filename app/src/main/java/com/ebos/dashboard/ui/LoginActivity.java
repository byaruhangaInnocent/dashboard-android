package com.ebos.dashboard.ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.appcompat.app.AppCompatActivity;

import com.ebos.dashboard.AppContainer;
import com.ebos.dashboard.EbosApp;
import com.ebos.dashboard.R;
import com.ebos.dashboard.auth.AuthRepository;
import com.ebos.dashboard.databinding.ActivityLoginBinding;

public class LoginActivity extends AppCompatActivity {

    private ActivityLoginBinding ui;
    private AppContainer container;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        container = ((EbosApp) getApplication()).container();
        ui = ActivityLoginBinding.inflate(getLayoutInflater());
        setContentView(ui.getRoot());

        ui.signInButton.setOnClickListener(v -> attemptLogin());
        ui.passwordInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });

        // Already signed in (works offline): go straight to the app.
        setBusy(true);
        container.io().execute(() -> {
            final boolean signedIn = container.auth().isSignedIn();
            runOnUiThread(() -> {
                if (signedIn) {
                    openMain();
                } else {
                    setBusy(false);
                    if (getIntent().getBooleanExtra("accountRemoved", false)) {
                        showError(getString(R.string.account_removed));
                    }
                }
            });
        });
    }

    private void attemptLogin() {
        final String email = String.valueOf(ui.emailInput.getText());
        final String password = String.valueOf(ui.passwordInput.getText());
        if (email.trim().isEmpty() || password.isEmpty()) {
            showError(getString(R.string.sign_in_hint));
            return;
        }
        setBusy(true);
        ui.errorText.setVisibility(View.GONE);
        container.io().execute(() -> {
            final AuthRepository.LoginResult result = container.auth().login(email, password);
            runOnUiThread(() -> {
                if (result.status == AuthRepository.LoginStatus.SUCCESS) {
                    openMain();
                } else {
                    setBusy(false);
                    showError(result.message);
                }
            });
        });
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private void showError(String message) {
        ui.errorText.setText(message);
        ui.errorText.setVisibility(View.VISIBLE);
    }

    private void setBusy(boolean busy) {
        ui.progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        ui.signInButton.setEnabled(!busy);
    }
}
