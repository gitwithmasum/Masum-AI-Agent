package com.gitwithmasum.masumai;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.voice.VoiceInteractionService;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import java.util.ArrayList;
import java.util.Locale;

public class CirillaVoiceInteractionService extends VoiceInteractionService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SpeechRecognizer recognizer;
    private boolean awake = false;
    private boolean listening = false;
    private String persona = "cirilla";
    private VoiceCommandRouter router;
    private int consecutiveErrors = 0;
    private boolean preferOnDevice = true;
    private static volatile boolean runtimeReady = false;

    @Override
    public void onReady() {
        super.onReady();
        runtimeReady = true;
        router = new VoiceCommandRouter(this);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            startRecognizer();
        }
    }

    @Override
    public void onShutdown() {
        runtimeReady = false;
        stopRecognizer();
        super.onShutdown();
    }

    @Override
    public void onDestroy() {
        runtimeReady = false;
        stopRecognizer();
        if (router != null) router.shutdown();
        super.onDestroy();
    }

    public static boolean isRuntimeReady() {
        return runtimeReady;
    }

    private long retryDelay(int error) {
        if (
            error == SpeechRecognizer.ERROR_NO_MATCH ||
            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
        ) {
            return 650L;
        }

        if (
            error ==
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY
        ) {
            return 1600L;
        }

        int step = Math.min(
            consecutiveErrors,
            4
        );

        return Math.min(
            8000L,
            700L * (1L << step)
        );
    }

    private void rebuildRecognizer(
        long delayMs
    ) {
        handler.postDelayed(() -> {
            listening = false;

            if (recognizer != null) {
                try {
                    recognizer.cancel();
                } catch (Exception ignored) {}

                try {
                    recognizer.destroy();
                } catch (Exception ignored) {}

                recognizer = null;
            }

            preferOnDevice = !preferOnDevice;
            startRecognizer();
        }, delayMs);
    }

    private void startRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return;

        handler.post(() -> {
            try {
                if (recognizer == null) {
                    if (preferOnDevice && Build.VERSION.SDK_INT >= 31 &&
                        SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) {
                        try {
                            recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
                        } catch (Throwable t) {
                            recognizer = null;
                        }
                    }
                    if (recognizer == null) {
                        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
                    }
                    recognizer.setRecognitionListener(new Listener());
                }
                listenAgain(250);
            } catch (Exception ignored) {
                listenAgain(1500);
            }
        });
    }

    private void stopRecognizer() {
        handler.removeCallbacksAndMessages(null);
        listening = false;
        if (recognizer != null) {
            try { recognizer.cancel(); } catch (Exception ignored) {}
            recognizer.destroy();
            recognizer = null;
        }
    }

    private Intent recognitionIntent() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        );
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
        intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);

        String languageMode = getSharedPreferences(
            "masum_mobile",
            MODE_PRIVATE
        ).getString("voice_language", "auto");

        if ("bn".equals(languageMode)) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD");
        } else if ("en".equals(languageMode)) {
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US");
        }

        // Allow online or offline recognition so it doesn't fail if offline model is not downloaded
        intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
        return intent;
    }

    private void listenAgain(long delayMs) {
        handler.postDelayed(() -> {
            if (recognizer == null || listening) return;
            try {
                listening = true;
                recognizer.startListening(recognitionIntent());
            } catch (Exception ignored) {
                listening = false;
                listenAgain(1200);
            }
        }, delayMs);
    }

    private boolean hasWake(String text) {
        String value = text.toLowerCase(Locale.ROOT);
        if ("geralt".equals(persona)) {
            return value.contains("hey geralt") ||
                   value.contains("geralt") ||
                   value.contains("gerald") ||
                   value.contains("গেরাল্ট");
        }
        return value.contains("hey cirilla") ||
               value.contains("cirilla") ||
               value.contains("sirilla") ||
               value.contains("cirila") ||
               value.contains("সিরিলা");
    }

    private String stripWake(String text) {
        return text
            .replaceAll("(?i)hey\\s+(cirilla|sirilla|cirila|geralt|gerald)[,.:;!?\\s-]*", "")
            .replaceAll("(?i)\\b(cirilla|sirilla|cirila|geralt|gerald)\\b[,.:;!?\\s-]*", "")
            .replace("হেই সিরিলা", "")
            .replace("সিরিলা", "")
            .replace("হেই গেরাল্ট", "")
            .replace("গেরাল্ট", "")
            .trim();
    }

    private void handleText(String text) {
        if (text == null || text.trim().isEmpty()) return;

        if (!awake) {
            if (!hasWake(text)) return;
            awake = true;
            String inline = stripWake(text);
            if (!inline.isEmpty()) {
                route(inline);
                awake = router != null && router.hasPendingConfirmation();
            } else {
                router.speak("Yes?");
            }
            return;
        }

        route(text);
        awake = router != null && router.hasPendingConfirmation();
    }

    private void route(String command) {
        String normalized = command.trim().toLowerCase(Locale.ROOT);

        if (normalized.matches(".*(switch to|use)\\s+geralt.*") ||
            normalized.contains("গেরাল্ট মোড") ||
            normalized.contains("গেরাল্ট চালু")) {
            persona = "geralt";
        } else if (normalized.matches(".*(switch to|use)\\s+cirilla.*") ||
            normalized.contains("সিরিলা মোড") ||
            normalized.contains("সিরিলা চালু")) {
            persona = "cirilla";
        }

        router.execute(command, persona);
    }

    private class Listener implements RecognitionListener {
        @Override public void onReadyForSpeech(Bundle params) {}
        @Override public void onBeginningOfSpeech() {}
        @Override public void onRmsChanged(float rmsdB) {}
        @Override public void onBufferReceived(byte[] buffer) {}
        @Override public void onEndOfSpeech() {}

        @Override
        public void onError(int error) {
            listening = false;
            consecutiveErrors++;

            long delay =
                retryDelay(error);

            if (consecutiveErrors >= 5) {
                consecutiveErrors = 0;
                rebuildRecognizer(delay);
            } else {
                listenAgain(delay);
            }
        }

        @Override
        public void onResults(Bundle results) {
            listening = false;
            consecutiveErrors = 0;
            ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (list != null && !list.isEmpty()) {
                handleText(list.get(0));
            }
            listenAgain(250);
        }

        @Override
        public void onPartialResults(Bundle partialResults) {
            ArrayList<String> list = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (!awake && list != null && !list.isEmpty() && hasWake(list.get(0))) {
                awake = true;
            }
        }

        @Override public void onEvent(int eventType, Bundle params) {}
    }
}
