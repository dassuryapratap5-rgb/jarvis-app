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
import java.util.function.Consumer;
import java.util.regex.*;

public class MainActivity extends Activity {
    private WebView web;
    private TextToSpeech tts;
    private SpeechRecognizer ears;
    private Button mic;

    private static final String CALL = "(?i).*(\\bcall\\b|phone (karo|lagao)|कॉल|फोन (करो|लगाओ)).*";
    private static final String MSG = "(?i).*(\\bmessage\\b|\\bmsg\\b|\\bsms\\b|मैसेज).*";
    private static final String APPS = "(?i).*(alarm|अलार्म|youtube|instagram|spotify|whatsapp).*";

    private static final String VOICE_JS =
        "if(!window.speechSynthesis){"
      + "window.SpeechSynthesisUtterance=function(t){this.text=t||'';};"
      + "window.speechSynthesis={speaking:false,pending:false,"
      + "speak:function(u){Native.speak(String(u.text));if(u.onstart)u.onstart();"
      + "setTimeout(function(){if(u.onend)u.onend();},800+u.text.length*80);},"
      + "cancel:function(){Native.stop();},pause:function(){},resume:function(){},"
      + "getVoices:function(){return [];},addEventListener:function(){}};}";

    // Web page ke Send button se aayi command bhi pakadta hai
    private static final String SEND_JS =
        "if(!window.__j){window.__j=1;"
      + "var f=function(e){var i=document.querySelector('input[type=text],input:not([type]),textarea');"
      + "if(i&&i.value&&Native.command(i.value)){i.value='';e.preventDefault();e.stopImmediatePropagation();}};"
      + "document.addEventListener('click',function(e){var b=e.target.closest('button');"
      + "if(b&&b.textContent.trim()==='Send')f(e);},true);"
      + "document.addEventListener('keydown',function(e){if(e.key==='Enter')f(e);},true);}";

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
                v.evaluateJavascript(VOICE_JS + SEND_JS, null);
            }
        });
        web.loadUrl("https://dassuryapratap5-rgb.github.io/Jarvis-/");
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));
        mic = new Button(this);
        mic.setText("BOLIYE v3");
        mic.setOnClickListener(v -> listen());
        root.addView(mic);
        setContentView(root);

        ears = SpeechRecognizer.createSpeechRecognizer(this);
        ears.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle b) { mic.setText("SUN RAHA HOON..."); }
            public void onResults(Bundle b) {
                mic.setText("BOLIYE v3");
                ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (r != null && !r.isEmpty() && !command(r.get(0))) sendToPage(r.get(0));
            }
            public void onError(int e) {
                mic.setText("BOLIYE v3");
                say("Sunai nahi diya, error " + e);
            }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float v) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() {}
            public void onPartialResults(Bundle b) {}
            public void onEvent(int t, Bundle b) {}
        });
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_CONTACTS}, 1);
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
    public boolean command(String text) {
        String c = text.toLowerCase().trim();
        if (!c.matches(CALL) && !c.matches(MSG) && !c.matches(APPS)) return false;
        runOnUiThread(() -> run(c));
        return true;
    }

    private void run(String c) {
        if (c.matches(MSG)) message(c);
        else if (c.matches(CALL)) {
            String name = clean(c.replaceAll(
                    "\\b(call|phone|ko|karo|kar|do|lagao|laga|please|jarvis|hey)\\b|कॉल|फोन|को|करो|लगाओ", " "));
            find(name, number -> go(Intent.ACTION_DIAL, "tel:" + Uri.encode(number)));
        }
        else if (c.contains("alarm") || c.contains("अलार्म")) setAlarm(c);
        else if (c.contains("youtube"))
            open("com.google.android.youtube", "https://youtube.com");
        else if (c.contains("instagram"))
            open("com.instagram.android", "https://instagram.com");
        else if (c.contains("spotify"))
            open("com.spotify.music", "https://open.spotify.com");
        else open("com.whatsapp", "https://wa.me");
    }

    // "mama ko message karo ki ..." ya "message mama saying ..."
    private void message(String c) {
        boolean wa = c.contains("whatsapp");
        String s = clean(c.replaceAll("\\b(whatsapp|jarvis|hey|please|send|a|pe|par)\\b", " "));
        String word = "(?:message|msg|sms|मैसेज)";
        Matcher m = Pattern.compile("^(.+?) (?:ko|को) " + word
                + "(?: (?:karo|kar do|bhejo|likho|करो|भेजो))?(?: (?:ki|कि))?(.*)$").matcher(s);
        if (!m.find()) {
            m = Pattern.compile("^" + word + " (?:to )?(.+?)(?: (?:saying|that|ki) (.*))?$").matcher(s);
            if (!m.find()) { say("Boliye: mama ko message karo ki..."); return; }
        }
        String body = m.group(2) == null ? "" : m.group(2).trim();
        find(m.group(1).trim(), number -> {
            if (wa) {
                String d = number.replaceAll("\\D", "");
                if (d.length() == 10) d = "91" + d;
                go(Intent.ACTION_VIEW, "https://wa.me/" + d + "?text=" + Uri.encode(body));
            } else {
                tts.stop();
                startActivity(new Intent(Intent.ACTION_SENDTO,
                        Uri.parse("smsto:" + Uri.encode(number)))
                        .putExtra("sms_body", body));
            }
        });
    }

    private String clean(String s) {
        return s.replaceAll("\\s+", " ").trim();
    }

    private void find(String name, Consumer<String> then) {
        if (name.isEmpty()) { say("Kiska number?"); return; }
        if (name.matches("[+\\d ]{3,}")) { then.accept(name); return; }
        if (!allowed(Manifest.permission.READ_CONTACTS)) { say("Contacts permission dijiye"); return; }
        ArrayList<String> labels = new ArrayList<>();
        ArrayList<String> numbers = new ArrayList<>();
        try (Cursor q = getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER},
                Phone.DISPLAY_NAME + " LIKE ?",
                new String[]{"%" + name + "%"}, Phone.DISPLAY_NAME)) {
            while (q != null && q.moveToNext()) {
                labels.add(q.getString(0) + "\n" + q.getString(1));
                numbers.add(q.getString(1));
            }
        }
        if (numbers.isEmpty()) say(name + " contacts mein nahi mila");
        else if (numbers.size() == 1) then.accept(numbers.get(0));
        else new AlertDialog.Builder(this).setTitle("Kaunsa number?")
                .setItems(labels.toArray(new String[0]), (d, i) -> then.accept(numbers.get(i)))
                .show();
    }

    private void go(String action, String uri) {
        tts.stop();
        startActivity(new Intent(action, Uri.parse(uri)));
    }

    private void open(String pkg, String url) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startActivity(i);
    }

    private void setAlarm(String c) {
        Matcher m = Pattern.compile("(\\d{1,2})(?:[:. ](\\d{2}))?").matcher(c);
        if (!m.find()) { say("Time bhi boliye"); return; }
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        if (c.matches(".*(p\\.?m|shaam|sham|raat|dopahar|शाम|रात).*") && h < 12) h += 12;
        if (c.matches(".*(a\\.m|\\bam\\b|subah|सुबह).*") && h == 12) h = 0;
        if (h > 23 || min > 59) { say("Time samajh nahi aaya"); return; }
        startActivity(new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, h)
                .putExtra(AlarmClock.EXTRA_MINUTES, min));
    }

    private void sendToPage(String text) {
        web.evaluateJavascript("(function(t){"
                + "var i=document.querySelector('input[type=text],input:not([type]),textarea');"
                + "var b=[...document.querySelectorAll('button')].find(x=>x.textContent.trim()==='Send');"
                + "if(i&&b){i.value=t;b.click();}})(" + JSONObject.quote(text) + ")", null);
    }

    @JavascriptInterface
    public void speak(String text) {
        boolean hindi = text.matches("(?s).*[\\u0900-\\u097F].*");
        tts.setLanguage(new Locale(hindi ? "hi" : "en", "IN"));
        tts.setPitch(0.75f);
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

    private void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
        speak(s);
    }
}
