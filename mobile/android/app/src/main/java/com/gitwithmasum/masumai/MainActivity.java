package com.gitwithmasum.masumai;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.service.voice.VoiceInteractionService;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONObject;
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning;

public class MainActivity extends Activity {
    private static final int MIC_REQUEST = 41;
    private static final int PHONE_REQUEST = 43;
    private static final int CONTACT_REQUEST = 44;
    private static final int NOTIFICATION_REQUEST = 45;
    private static final int CAMERA_REQUEST = 46;
    private static final int SPEECH_REQUEST = 99;
    private VoiceCommandRouter commandRouter;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(40, 48, 40, 48);
        root.setBackgroundColor(Color.rgb(5, 11, 21));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("MASUM AI AGENT\nMobile Companion 1.0.2 RC1");
        title.setTextColor(Color.rgb(103, 232, 255));
        title.setTextSize(26);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(title, matchWrap());

        TextView intro = new TextView(this);
        intro.setText(
            "\nOne-time Android setup:\n" +
            "1. Allow microphone\n" +
            "2. Set Masum AI Agent as Default Assistant\n" +
            "3. Allow phone call control for SIM calls\n" +
            "4. Enable Notification Access for calls, notifications and direct replies\n" +
            "5. Optional: enable Accessibility Voice Control\n" +
            "6. Allow Contacts + Outgoing Calls for name-based calling\n" +
            "7. Allow Reminder Notifications\n" +
            "8. Allow Flashlight access\n" +
            "9. Allow system settings / DND on first use when Android asks\n" +
            "10. Pair with the Windows companion for unified laptop + mobile AI\n\n" +
            "Cirilla/Geralt never auto-answer calls. A call action only runs after your explicit voice command."
        );
        intro.setTextColor(Color.WHITE);
        intro.setTextSize(16);
        root.addView(intro, matchWrap());

        status = new TextView(this);
        status.setTextColor(Color.rgb(121, 242, 178));
        status.setTextSize(15);
        status.setPadding(0, 24, 0, 24);
        root.addView(status, matchWrap());

        Button mic = button("1 — ALLOW MICROPHONE");
        mic.setOnClickListener(v -> requestMic());
        root.addView(mic, matchWrap());

        Button assistant = button("2 — SET AS DEFAULT ASSISTANT");
        assistant.setOnClickListener(v -> requestAssistantRole());
        root.addView(assistant, matchWrap());

        Button phone = button("3 — ALLOW SIM CALL CONTROL");
        phone.setOnClickListener(v -> requestPhoneControl());
        root.addView(phone, matchWrap());

        Button notifications = button("4 — ENABLE CALL + MESSAGE NOTIFICATION ACCESS");
        notifications.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            } catch (Exception error) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        });
        root.addView(notifications, matchWrap());

        Button accessibility = button("5 — ENABLE ACCESSIBILITY VOICE CONTROL");
        accessibility.setOnClickListener(v -> startActivity(
            new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        ));
        root.addView(accessibility, matchWrap());

        Button contacts = button("6 — ALLOW CONTACTS + OUTGOING CALLS");
        contacts.setOnClickListener(v -> requestContactActions());
        root.addView(contacts, matchWrap());

        Button reminderNotifications = button("7 — ALLOW REMINDER NOTIFICATIONS");
        reminderNotifications.setOnClickListener(v -> requestReminderNotifications());
        root.addView(reminderNotifications, matchWrap());

        Button flashlightPermission = button("8 — ALLOW FLASHLIGHT ACCESS");
        flashlightPermission.setOnClickListener(v -> requestFlashlightPermission());
        root.addView(flashlightPermission, matchWrap());

        TextView securityTitle = new TextView(this);
        securityTitle.setText("\nSECURITY + HEALTH");
        securityTitle.setTextColor(Color.rgb(103, 232, 255));
        securityTitle.setTextSize(17);
        root.addView(securityTitle, matchWrap());

        Button securityCenter = button(
            "OPEN SECURITY + PERMISSION CENTER"
        );
        securityCenter.setOnClickListener(v ->
            startActivity(
                new Intent(
                    this,
                    SecurityCenterActivity.class
                )
            )
        );
        root.addView(securityCenter, matchWrap());

        Button reliabilityCenter = button(
            "OPEN RELIABILITY CENTER"
        );
        reliabilityCenter.setOnClickListener(v ->
            startActivity(
                new Intent(
                    this,
                    ReliabilityCenterActivity.class
                )
            )
        );
        root.addView(
            reliabilityCenter,
            matchWrap()
        );

        Button speakButton = button(
            "🎙️ TAP TO TALK / TEST VOICE"
        );
        speakButton.setOnClickListener(v -> launchSpeechRecognizer());
        root.addView(speakButton, matchWrap());

        Button readinessCheck = button(
            "RUN FIRST-RUN READINESS CHECK"
        );
        readinessCheck.setOnClickListener(v -> {
            updateStatus();
            status.append(
                "\n\nFIRST-RUN READINESS\n" +
                SecurityHealthManager.spokenSummary(this) +
                "\n" +
                ReliabilityHealthManager.spokenSummary(this)
            );

            if (BridgeClient.isConfigured(this)) {
                BridgeClient.send(
                    this,
                    "brain_status",
                    (ok, message) -> runOnUiThread(() ->
                        status.append(
                            "\nUnified brain: " +
                            (ok ? "READY — " : "CHECK NEEDED — ") +
                            message
                        )
                    )
                );
            } else {
                status.append(
                    "\nUnified brain: pair the Windows companion first."
                );
            }
        });
        root.addView(readinessCheck, matchWrap());

        TextView languageTitle = new TextView(this);
        languageTitle.setText("\nVOICE LANGUAGE");
        languageTitle.setTextColor(Color.rgb(103, 232, 255));
        languageTitle.setTextSize(17);
        root.addView(languageTitle, matchWrap());

        Button language = button(languageButtonText());
        language.setOnClickListener(v -> {
            cycleVoiceLanguage();
            language.setText(languageButtonText());
            updateStatus();
        });
        root.addView(language, matchWrap());

        TextView bridgeTitle = new TextView(this);
        bridgeTitle.setText("\nUNIFIED MOBILE ↔ LAPTOP AI BRIDGE");
        bridgeTitle.setTextColor(Color.rgb(103, 232, 255));
        bridgeTitle.setTextSize(17);
        root.addView(bridgeTitle, matchWrap());

        EditText bridgeUrl = new EditText(this);
        bridgeUrl.setHint("Bridge URL e.g. http://192.168.0.5:8767");
        bridgeUrl.setSingleLine(true);
        bridgeUrl.setText(BridgeClient.getUrl(this));
        root.addView(bridgeUrl, matchWrap());

        EditText bridgeKey = new EditText(this);
        bridgeKey.setHint("Pairing key from laptop");
        bridgeKey.setSingleLine(true);
        bridgeKey.setInputType(
            android.text.InputType.TYPE_CLASS_TEXT |
            android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        );
        bridgeKey.setText(BridgeClient.getSecret(this));
        root.addView(bridgeKey, matchWrap());

        Button discoverBridge = button("FIND LAPTOP ON WI-FI");
        root.addView(discoverBridge, matchWrap());
        discoverBridge.setOnClickListener(v -> {
            if (bridgeKey.getText().toString().trim().isEmpty()) {
                android.widget.Toast.makeText(this,
                    "Enter your pairing key or scan the laptop QR first.",
                    android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            BridgeClient.savePairing(this,
                bridgeUrl.getText().toString().trim(),
                bridgeKey.getText().toString().trim());
            discoverBridge.setEnabled(false);
            BridgeClient.discover(this, (ok, message) ->
                runOnUiThread(() -> {
                    discoverBridge.setEnabled(true);
                    if (ok) bridgeUrl.setText(BridgeClient.getUrl(this));
                    android.widget.Toast.makeText(this, message,
                        android.widget.Toast.LENGTH_LONG).show();
                }));
        });

        Button qrBridge = button("SCAN LAPTOP PAIRING QR");
        root.addView(qrBridge, matchWrap());
        qrBridge.setOnClickListener(v -> {
            GmsBarcodeScanning.getClient(this).startScan()
                .addOnSuccessListener(barcode -> {
                    try {
                        JSONObject data = new JSONObject(barcode.getRawValue());
                        if (!"masum-pair-v1".equals(data.optString("type")))
                            throw new IllegalArgumentException("Not a Masum pairing QR");
                        String url = data.optString("url").trim();
                        String key = data.optString("key").trim();
                        if (!url.startsWith("http://") || !url.endsWith(":8767") ||
                            key.length() < 32)
                            throw new IllegalArgumentException("Invalid pairing QR");
                        bridgeUrl.setText(url);
                        bridgeKey.setText(key);
                        BridgeClient.savePairing(this, url, key);
                        android.widget.Toast.makeText(this,
                            "QR imported. Tap SAVE + TEST to connect.",
                            android.widget.Toast.LENGTH_LONG).show();
                    } catch (Exception error) {
                        android.widget.Toast.makeText(this,
                            "Invalid Masum AI pairing QR.",
                            android.widget.Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(error ->
                    android.widget.Toast.makeText(this,
                        "QR scanner unavailable. Use manual pairing or Find Laptop.",
                        android.widget.Toast.LENGTH_LONG).show());
        });

        Button saveBridge = button("SAVE + TEST UNIFIED AI PAIRING");
        root.addView(saveBridge, matchWrap());

        TextView bridgeFeedback = new TextView(this);
        bridgeFeedback.setTextColor(Color.rgb(121, 242, 178));
        bridgeFeedback.setTextSize(15);
        bridgeFeedback.setPadding(0, 12, 0, 20);
        bridgeFeedback.setText("Enter your laptop URL and private pairing key.");
        root.addView(bridgeFeedback, matchWrap());

        saveBridge.setOnClickListener(v -> {
            String url = bridgeUrl.getText().toString().trim();
            String secret = bridgeKey.getText().toString().trim();
            if (url.isEmpty() || secret.isEmpty()) {
                bridgeFeedback.setTextColor(Color.rgb(255, 165, 146));
                bridgeFeedback.setText("Both Bridge URL and Pairing Key are required.");
                return;
            }
            BridgeClient.savePairing(this, url, secret);
            bridgeFeedback.setTextColor(Color.rgb(103, 232, 255));
            bridgeFeedback.setText("Connecting to laptop bridge... Please wait.");
            saveBridge.setEnabled(false);
            BridgeClient.send(
                this,
                "status",
                (ok, message) -> runOnUiThread(() -> {
                    saveBridge.setEnabled(true);
                    updateStatus();
                    bridgeFeedback.setTextColor(ok
                        ? Color.rgb(121, 242, 178)
                        : Color.rgb(255, 165, 146));
                    bridgeFeedback.setText(
                        "Bridge test: " +
                        (ok ? "CONNECTED — " : "FAILED — ") +
                        message
                    );
                })
            );
        });

        Button settings = button("OPEN VOICE / ASSISTANT SETTINGS");
        settings.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));
            } catch (Exception error) {
                startActivity(new Intent(Settings.ACTION_SETTINGS));
            }
        });
        root.addView(settings, matchWrap());

        TextView commands = new TextView(this);
        commands.setText(
            "\nCALL VOICE EXAMPLES\n\n" +
            "Hey Cirilla, answer the call\n" +
            "Hey Cirilla, receive the call\n" +
            "Hey Cirilla, reject the call\n" +
            "Hey Cirilla, who is calling?\n" +
            "Hey Cirilla, answer WhatsApp call\n" +
            "Hey Cirilla, reject WhatsApp call\n" +
            "Hey Cirilla, answer Messenger call\n" +
            "Hey Cirilla, reject Messenger call\n\n" +
            "MESSAGE VOICE EXAMPLES\n\n" +
            "Hey Cirilla, read latest notification\n" +
            "Hey Cirilla, list notifications\n" +
            "Hey Cirilla, read latest WhatsApp message\n" +
            "Hey Cirilla, read latest Messenger message\n" +
            "Hey Cirilla, reply WhatsApp I will call you later\n" +
            "Hey Cirilla, reply Messenger Okay I am coming\n" +
            "হেই সিরিলা, সর্বশেষ নোটিফিকেশন পড়ো\n" +
            "হেই সিরিলা, হোয়াটসঅ্যাপে রিপ্লাই দাও আমি পরে কল করব\n\n" +
            "LAPTOP BRIDGE EXAMPLES\n\n" +
            "Hey Cirilla, open VS Code on laptop\n" +
            "Hey Cirilla, open Chrome on laptop\n" +
            "হেই সিরিলা, ল্যাপটপে ভিএস কোড খোলো\n" +
            "হেই সিরিলা, ল্যাপটপে ক্রোম খোলো\n" +
            "হেই সিরিলা, ল্যাপটপ স্ট্যাটাস\n\n" +
            "OTHER EXAMPLES\n\n" +
            "Hey Cirilla, open Chrome\n" +
            "Hey Cirilla, open YouTube\n" +
            "Hey Cirilla, open Gmail\n" +
            "Hey Cirilla, open WhatsApp\n" +
            "Hey Cirilla, volume up\n" +
            "Hey Cirilla, go home\n" +
            "Hey Cirilla, scroll down\n" +
            "Hey Cirilla, click Send\n" +
            "Hey Cirilla, call Rahim\n" +
            "Hey Cirilla, send SMS to Rahim saying I am coming\n" +
            "Hey Cirilla, WhatsApp Rahim saying I will call later\n" +
            "হেই সিরিলা, রহিমকে কল করো\n" +
            "হেই সিরিলা, রহিমকে এসএমএস করো আমি আসছি\n" +
            "হেই সিরিলা, রহিমকে হোয়াটসঅ্যাপ করো আমি পরে কল করব\n\n" +
            "PRODUCTIVITY EXAMPLES\n\n" +
            "Hey Cirilla, set alarm for 7 AM\n" +
            "Hey Cirilla, set a 25 minute timer\n" +
            "Hey Cirilla, remind me in 20 minutes to submit assignment\n" +
            "Hey Cirilla, take note buy perfume samples\n" +
            "Hey Cirilla, read my notes\n" +
            "হেই সিরিলা, সকাল ৭টায় অ্যালার্ম দাও\n" +
            "হেই সিরিলা, ২৫ মিনিটের টাইমার দাও\n" +
            "হেই সিরিলা, ২০ মিনিট পরে অ্যাসাইনমেন্ট জমা দিতে মনে করিয়ে দিও\n" +
            "হেই সিরিলা, নোট করো কাল research paper দেখব\n\n" +
            "PHONE CONTROL EXAMPLES\n\n" +
            "Hey Cirilla, flashlight on\n" +
            "Hey Cirilla, battery status\n" +
            "Hey Cirilla, brightness 60 percent\n" +
            "Hey Cirilla, do not disturb on\n" +
            "Hey Cirilla, auto rotate off\n" +
            "Hey Cirilla, play music\n" +
            "Hey Cirilla, next song\n" +
            "Hey Cirilla, take screenshot\n" +
            "Hey Cirilla, hotspot settings\n" +
            "হেই সিরিলা, টর্চ চালু করো\n" +
            "হেই সিরিলা, ব্যাটারি কত\n" +
            "হেই সিরিলা, ব্রাইটনেস ৬০ পারসেন্ট করো\n" +
            "হেই সিরিলা, স্ক্রিনশট নাও\n\n" +
            "SCREEN-AWARE EXAMPLES\n\n" +
            "Hey Cirilla, what is on my screen?\n" +
            "Hey Cirilla, find Submit\n" +
            "Hey Cirilla, scroll until you find Settings\n" +
            "হেই সিরিলা, স্ক্রিনে কী আছে?\n" +
            "হেই সিরিলা, Submit খুঁজে বের করো\n" +
            "হেই সিরিলা, Settings পাওয়া পর্যন্ত স্ক্রল করো\n\n" +
            "SMART APP AUTOMATION EXAMPLES\n\n" +
            "Hey Cirilla, YouTube search Python functions\n" +
            "Hey Cirilla, Chrome search machine learning roadmap\n" +
            "Hey Cirilla, Maps search BUBT\n" +
            "Hey Cirilla, navigate to BUBT\n" +
            "Hey Cirilla, search Masum AI Agent on GitHub\n" +
            "Hey Cirilla, search Notion on Play Store\n" +
            "Hey Cirilla, open WhatsApp chat with Rahim\n" +
            "হেই সিরিলা, ইউটিউবে Python functions সার্চ করো\n" +
            "হেই সিরিলা, ম্যাপে BUBT খুঁজে দাও\n" +
            "হেই সিরিলা, BUBT-তে নেভিগেট করো\n" +
            "হেই সিরিলা, রহিমের হোয়াটসঅ্যাপ চ্যাট খোলো\n\n" +
            "CAMERA + VISUAL EXAMPLES\n\n" +
            "Hey Cirilla, scan this document\n" +
            "Hey Cirilla, read text with camera\n" +
            "Hey Cirilla, what do you see?\n" +
            "Hey Cirilla, describe with camera\n" +
            "হেই সিরিলা, ডকুমেন্ট স্ক্যান করো\n" +
            "হেই সিরিলা, ক্যামেরা দিয়ে লেখা পড়ো\n" +
            "হেই সিরিলা, ক্যামেরা দিয়ে কী দেখছ বলো\n\n" +
            "UNIFIED AI BRAIN EXAMPLES\n\n" +
            "Hey Cirilla, brain status\n" +
            "Hey Cirilla, ask AI explain machine learning simply\n" +
            "Hey Cirilla, explain polymorphism in Bangla\n" +
            "Hey Cirilla, summarize my Gmail\n" +
            "Hey Cirilla, analyze my GitHub repository\n" +
            "হেই সিরিলা, এআইকে জিজ্ঞেস করো machine learning কী\n" +
            "হেই সিরিলা, আমার GitHub repository analyze করো\n" +
            "Hey Cirilla, switch to Geralt"
        );
        commands.setTextColor(Color.LTGRAY);
        commands.setTextSize(15);
        root.addView(commands, matchWrap());

        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private LinearLayout.LayoutParams matchWrap() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 10, 0, 10);
        return params;
    }

    private Button button(String label) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        return button;
    }

    private void requestMic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_REQUEST);
        } else {
            updateStatus();
        }
    }

    private void requestPhoneControl() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            updateStatus();
            return;
        }

        boolean answer = checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS)
            == PackageManager.PERMISSION_GRANTED;
        boolean state = checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
            == PackageManager.PERMISSION_GRANTED;

        if (!answer || !state) {
            requestPermissions(
                new String[]{
                    Manifest.permission.ANSWER_PHONE_CALLS,
                    Manifest.permission.READ_PHONE_STATE
                },
                PHONE_REQUEST
            );
        } else {
            updateStatus();
        }
    }

    private void requestContactActions() {
        boolean contacts =
            checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
        boolean calling =
            checkSelfPermission(Manifest.permission.CALL_PHONE)
                == PackageManager.PERMISSION_GRANTED;

        if (!contacts || !calling) {
            requestPermissions(
                new String[]{
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.CALL_PHONE
                },
                CONTACT_REQUEST
            );
        } else {
            updateStatus();
        }
    }

    private void requestFlashlightPermission() {
        if (
            checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                new String[]{
                    Manifest.permission.CAMERA
                },
                CAMERA_REQUEST
            );
        } else {
            updateStatus();
        }
    }

    private void requestReminderNotifications() {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                new String[]{
                    Manifest.permission.POST_NOTIFICATIONS
                },
                NOTIFICATION_REQUEST
            );
        } else {
            updateStatus();
        }
    }

    private void requestAssistantRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = getSystemService(RoleManager.class);
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_ASSISTANT)) {
                startActivityForResult(
                    roleManager.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),
                    42
                );
                return;
            }
        }

        try {
            startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));
        } catch (Exception error) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private boolean hasNotificationAccess() {
        String enabled = Settings.Secure.getString(
            getContentResolver(),
            "enabled_notification_listeners"
        );
        if (enabled == null) return false;

        String component = new ComponentName(
            this,
            CallNotificationService.class
        ).flattenToString();

        return enabled.contains(component);
    }

    private SharedPreferences mobilePrefs() {
        return getSharedPreferences(
            "masum_mobile",
            MODE_PRIVATE
        );
    }

    private String voiceLanguageMode() {
        return mobilePrefs().getString(
            "voice_language",
            "auto"
        );
    }

    private String languageButtonText() {
        String mode = voiceLanguageMode();
        if ("bn".equals(mode)) {
            return "VOICE LANGUAGE: বাংলা";
        }
        if ("en".equals(mode)) {
            return "VOICE LANGUAGE: ENGLISH";
        }
        return "VOICE LANGUAGE: AUTO";
    }

    private void cycleVoiceLanguage() {
        String mode = voiceLanguageMode();
        String next = "auto";

        if ("auto".equals(mode)) {
            next = "bn";
        } else if ("bn".equals(mode)) {
            next = "en";
        }

        mobilePrefs()
            .edit()
            .putString("voice_language", next)
            .apply();
    }

    private void updateStatus() {
        boolean mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED;

        boolean activeAssistant = VoiceInteractionService.isActiveService(
            this,
            new ComponentName(this, CirillaVoiceInteractionService.class)
        );

        boolean phoneControl = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            (
                checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS)
                    == PackageManager.PERMISSION_GRANTED &&
                checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                    == PackageManager.PERMISSION_GRANTED
            );

        boolean contactsReady =
            checkSelfPermission(Manifest.permission.READ_CONTACTS)
                == PackageManager.PERMISSION_GRANTED;
        boolean outgoingReady =
            checkSelfPermission(Manifest.permission.CALL_PHONE)
                == PackageManager.PERMISSION_GRANTED;

        boolean reminderNotificationsReady =
            Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED;

        boolean flashlightReady =
            checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED;

        status.setText(
            "Microphone: " + (mic ? "READY" : "PERMISSION NEEDED") +
            "\nDefault Assistant: " + (activeAssistant ? "MASUM AI ACTIVE" : "NOT SELECTED") +
            "\nSIM Call Control: " + (phoneControl ? "READY" : "PERMISSION NEEDED") +
            "\nCall + Message Notification Access: " + (hasNotificationAccess() ? "READY" : "NOTIFICATION ACCESS NEEDED") +
            "\nAccessibility: " + (CirillaAccessibilityService.isRunning() ? "ENABLED" : "OPTIONAL / OFF") +
            "\nContacts: " + (contactsReady ? "READY" : "PERMISSION NEEDED") +
            "\nOutgoing Call: " + (outgoingReady ? "READY" : "DIALER FALLBACK") +
            "\nReminder Notifications: " + (reminderNotificationsReady ? "READY" : "PERMISSION NEEDED") +
            "\nFlashlight: " + (flashlightReady ? "READY" : "PERMISSION NEEDED") +
            "\nVoice Language: " + voiceLanguageMode().toUpperCase(Locale.ROOT) +
            "\nLaptop Bridge: " + (BridgeClient.isConfigured(this) ? "PAIRED" : "NOT PAIRED")
        );
    }

    private void launchSpeechRecognizer() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, MIC_REQUEST);
            return;
        }
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            String languageMode = voiceLanguageMode();
            if ("bn".equals(languageMode)) {
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD");
            } else if ("en".equals(languageMode)) {
                intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US");
            }
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a command e.g. 'open Chrome on laptop'...");
            startActivityForResult(intent, SPEECH_REQUEST);
        } catch (Exception e) {
            if (status != null) {
                status.setText("Speech recognizer unavailable on this device.");
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == SPEECH_REQUEST && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) {
                String spoken = results.get(0);
                if (commandRouter == null) {
                    commandRouter = new VoiceCommandRouter(this);
                }
                if (status != null) {
                    status.setText("🎙️ You said: \"" + spoken + "\"\nExecuting command...");
                }
                commandRouter.execute(spoken, "cirilla");
            }
        }
    }
}
