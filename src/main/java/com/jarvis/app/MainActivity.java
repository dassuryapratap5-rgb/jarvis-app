package com.jarvis.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.*;
import java.util.regex.*;

public class MainActivity extends Activity {
    private WebView web;
    private TextToSpeech tts;
    private SpeechRecognizer ears;
    private Button mic;

    private static final String VOICE_JS =
        "if(!window.speechSynthesis){"
      + "window.SpeechSynthesisUtterance=function(t){this.text=t||'';};"
      + "window.speechSynthesis={speaking:false,pending:false,"
      + "speak:function(u){Native.speak(String(u.text));"
      + "if(u.onstart)u.onstart();"
      + "setTimeout(function(){if(u.onend)u.onend();},800+u.text.length*80);},"
      + "cancel:function(){Native.stop();},pause:function(){},resume:function(){},"
      + "getVoices:function(){return [];},addEventListener:function(){}};}";

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        tts = new TextToSpeech(this, status -> {});
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.addJavascriptInterface(this, "Native");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String url, Bitmap icon) {
                v.evaluateJavascript(VOICE_JS, null);
            }
            @Override
            public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript(VOICE_JS, null);
            }
        });
        web.loadUrl("https://dassuryapratap5-rgb.github.io/Jarvis-/");
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        mic = new Button(this);
        mic.setText("BOLIYE");
        mic.setOnClickListener(v -> listen());
        root.addView(mic);
        setContentView(root);

        ears = SpeechRecognizer.createSpeechRecognizer(this);
        ears.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle b) { mic.setText("SUN RAHA HOON..."); }
            public void onResults(Bundle b) {
                mic.setText("BOLIYE");
                ArrayList<String> r =
                        b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (r != null && !r.isEmpty()) handle(r.get(0));
            }
            public void onError(int e) {
                mic.setText("BOLIYE");
                toast("Sunai nahi diya, error " + e);
            }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float v) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() {}
            public void onPartialResults(Bundle b) {}
            public void onEvent(int t, Bundle b) {}
        });

        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.CALL_PHONE}, 1);
    }

    private boolean allowed(String p) {
        return checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
    }

    private void listen() {
        if (!allowed(Manifest.permission.RECORD_AUDIO)) {
            say("Settings mein microphone permission dijiye");
            return;
        }
        tts.stop();
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        ears.startListening(i);
    }

    @JavascriptInterface
    public void speak(String text) {
        boolean hindi = text.matches("(?s).*[\\u0900-\\u097F].*");
        tts.setLanguage(new Locale(hindi ? "hi" : "en", "IN"));
        tts.setPitch(0.75f);
        tts.setSpeechRate(0.95f);
        tts.speak(text, TextToSpeech.QUEUE_ADD, null, "jarvis");
    }

    @JavascriptInterface
    public void stop() {
        tts.stop();
    }

    @Override
    protected void onDestroy() {
        ears.destroy();
        tts.shutdown();
        super.onDestroy();
    }

    private void handle(String text) {
        String c = text.toLowerCase();
        List<String> words = Arrays.asList(c.split("\\s+"));
        if (c.contains("alarm") || c.contains("अलार्म")) setAlarm(c);
        else if (words.contains("call") || words.contains("phone")
                || words.contains("कॉल") || words.contains("फोन")) call(words);
        else if (c.contains("youtube"))
            open("YouTube", "com.google.android.youtube", "https://youtube.com");
        else if (c.contains("instagram"))
            open("Instagram", "com.instagram.android", "https://instagram.com");
        else if (c.contains("spotify"))
            open("Spotify", "com.spotify.music", "https://open.spotify.com");
        else if (c.contains("whatsapp"))
            open("WhatsApp", "com.whatsapp", "https://wa.me");
        else sendToPage(text);
    }

    private void call(List<String> words) {
        List<String> skip = Arrays.asList("call", "phone", "ko", "karo", "kar",
                "do", "lagao", "laga", "please", "jarvis", "hey",
                "कॉल", "फोन", "को", "करो", "लगाओ");
        StringBuilder sb = new StringBuilder();
        for (String w : words)
            if (!skip.contains(w)) sb.append(w).append(' ');
        String name = sb.toString().trim();
        if (name.isEmpty()) { say("Kise call karna hai?"); return; }
        if (name.matches("[+\\d ]{3,}")) { confirm(name, name); return; }
        if (!allowed(Manifest.permission.READ_CONTACTS)) {
            say("Contacts permission dijiye");
            return;
        }
        ArrayList<String> names = new ArrayList<>();
        ArrayList<String> numbers = new ArrayList<>();
        try (Cursor q = getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER},
                Phone.DISPLAY_NAME + " LIKE ?",
                new String[]{"%" + name + "%"}, Phone.DISPLAY_NAME)) {
            while (q != null && q.moveToNext()) {
                names.add(q.getString(0));
                numbers.add(q.getString(1));
            }
        }
        if (names.isEmpty()) { say(name + " contacts mein nahi mila"); return; }
        String[] list = new String[names.size()];
        for (int i = 0; i < list.length; i++)
            list[i] = names.get(i) + "\n" + numbers.get(i);
        if (list.length == 1) { confirm(names.get(0), numbers.get(0)); return; }
        say("Kaunsa number?");
        new AlertDialog.Builder(this).setTitle("Kise call karein?")
                .setItems(list, (d, i) -> confirm(names.get(i), numbers.get(i)))
                .setNegativeButton("Cancel", null).show();
    }

    private void confirm(String name, String number) {
        say(name + " ko call karoon?");
        new AlertDialog.Builder(this).setTitle(name).setMessage(number)
                .setPositiveButton("Call", (d, w) -> {
                    String action = allowed(Manifest.permission.CALL_PHONE)
                            ? Intent.ACTION_CALL : Intent.ACTION_DIAL;
                    tts.stop();
                    startActivity(new Intent(action,
                            Uri.parse("tel:" + Uri.encode(number))));
                })
                .setNegativeButton("Nahi", null).show();
    }

    private void open(String name, String pkg, String url) {
        say(name + " khol raha hoon");
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startActivity(i);
    }

    private void setAlarm(String c) {
        Matcher m = Pattern.compile("(\\d{1,2})(?:[:. ](\\d{2}))?").matcher(c);
        if (!m.find()) { say("Time bhi boliye"); return; }
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        boolean pm = c.matches(".*(p\\.?m|shaam|sham|raat|dopahar|शाम|रात|दोपहर).*");
        boolean am = c.matches(".*(a\\.m|\\bam\\b|subah|सुबह).*");
        if (pm && h < 12) h += 12;
        if (am && h == 12) h = 0;
        if (h > 23 || min > 59) { say("Time samajh nahi aaya"); return; }
        try {
            startActivity(new Intent(AlarmClock.ACTION_SET_ALARM)
                    .putExtra(AlarmClock.EXTRA_HOUR, h)
                    .putExtra(AlarmClock.EXTRA_MINUTES, min));
            say("Alarm laga raha hoon");
        } catch (Exception e) {
            say("Clock app nahi mila");
        }
    }

    private void sendToPage(String text) {
        String js = "(function(t){"
                + "var i=document.querySelector('input[type=text],input:not([type]),textarea');"
                + "var b=[...document.querySelectorAll('button')]"
                + ".find(x=>x.textContent.trim()==='Send');"
                + "if(i&&b){i.value=t;i.dispatchEvent(new Event('input'));b.click();}"
                + "})(" + JSONObject.quote(text) + ")";
        web.evaluateJavascript(js, null);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
    }

    private void say(String s) {
        toast(s);
        speak(s);
    }
}
