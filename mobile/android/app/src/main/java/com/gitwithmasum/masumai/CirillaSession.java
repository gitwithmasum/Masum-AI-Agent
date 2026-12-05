package com.gitwithmasum.masumai;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.service.voice.VoiceInteractionSession;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;

public class CirillaSession extends VoiceInteractionSession {
    private TextView statusText;
    private SpeechRecognizer recognizer;
    private VoiceCommandRouter router;

    public CirillaSession(Context context) {
        super(context);
    }

    @Override
    public View onCreateContentView() {
        LinearLayout layout = new LinearLayout(getContext());
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.argb(220, 10, 16, 28));
        layout.setPadding(48, 64, 48, 64);

        statusText = new TextView(getContext());
        statusText.setText("🎙️ Cirilla is listening... Speak your command");
        statusText.setTextColor(Color.rgb(103, 232, 255));
        statusText.setTextSize(17);
        statusText.setGravity(Gravity.CENTER);
        layout.addView(statusText);

        return layout;
    }

    @Override
    public void onShow(Bundle args, int showFlags) {
        super.onShow(args, showFlags);
        if (router == null) {
            router = new VoiceCommandRouter(getContext());
        }
        if (statusText != null) {
            statusText.setText("🎙️ Cirilla is listening... Speak now");
        }
        startSessionListening();
    }

    private void startSessionListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(getContext())) return;
        try {
            if (recognizer != null) {
                try { recognizer.cancel(); } catch (Exception ignored) {}
                try { recognizer.destroy(); } catch (Exception ignored) {}
            }
            recognizer = SpeechRecognizer.createSpeechRecognizer(getContext());
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}

                @Override
                public void onError(int error) {
                    if (statusText != null) {
                        statusText.setText("Could not hear. Tap or press again.");
                    }
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> list = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (list != null && !list.isEmpty()) {
                        String text = list.get(0);
                        if (statusText != null) {
                            statusText.setText("Heard: " + text);
                        }
                        if (router != null) {
                            router.execute(text, "cirilla");
                        }
                    }
                    hide();
                }

                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}
            });

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
            recognizer.startListening(intent);
        } catch (Exception ignored) {}
    }

    @Override
    public void onHide() {
        if (recognizer != null) {
            try { recognizer.cancel(); } catch (Exception ignored) {}
            try { recognizer.destroy(); } catch (Exception ignored) {}
            recognizer = null;
        }
        super.onHide();
    }
}
