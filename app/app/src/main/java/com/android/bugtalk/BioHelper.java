package com.android.bugtalk;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import javax.crypto.Cipher;

public class BioHelper {
    private static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG;

    public interface Callback {
        void onSuccess();
        void onFail();
    }

    // [시큐어 코딩] V07: 지문 인증을 Keystore 키(CryptoObject)에 묶기 위한 콜백
    public interface CryptoCallback {
        void onSuccess(BiometricPrompt.CryptoObject crypto);
        void onFail();
    }

    public static boolean canUse(Context context) {
        return BiometricManager.from(context).canAuthenticate(AUTHENTICATORS)
                == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private static BiometricPrompt.PromptInfo info(String title, String subtitle, String negativeText) {
        return new BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText(negativeText)
                .setAllowedAuthenticators(AUTHENTICATORS)
                .build();
    }

    // [시큐어 코딩] V07: CryptoObject 를 넘겨, 실제 생체 인증이 있어야만 Cipher 가 동작한다
    public static void showForCrypto(FragmentActivity activity, String title, String subtitle,
                                     String negativeText, Cipher cipher, CryptoCallback callback) {
        BiometricPrompt prompt = new BiometricPrompt(activity,
                ContextCompat.getMainExecutor(activity),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override
                    public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                        callback.onSuccess(result.getCryptoObject());
                    }

                    @Override
                    public void onAuthenticationError(int errorCode, @NonNull CharSequence errString) {
                        callback.onFail();
                    }
                });
        prompt.authenticate(info(title, subtitle, negativeText), new BiometricPrompt.CryptoObject(cipher));
    }
}
