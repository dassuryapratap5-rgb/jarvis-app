package com.jarvis.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private WebView web;
    private TextToSpeech tts;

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

        Button mic = new Button(this);
        mic.setText("BOLIYE");
        mic.setOnClickListener(v -> { tts.stop(); listen(); });
        root.addView(mic);
        setContentView(root);
    }

    @JavascriptInterface
    public void speak(String text) {
        boolean hindi = text.matches("(?s).*[\\u0900-\\u097F].*");
        tts.setLanguage(new Locale(hindi ? "hi" : "en", "IN"));
        tts.speak(text, TextToSpeech.QUEUE_ADD, null, "jarvis");
    }

    @JavascriptInterface
    public void stop() {
        tts.stop();
    }

    @Override
    protected void onDestroy() {
        tts.shutdown();
        super.onDestroy();
    }

    private void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        try {
            startActivityForResult(i, 1);
        } catch (Exception e) {
            say("Voice input nahi mila");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != 1 || res != RESULT_OK || data == null) return;
        ArrayList<String> r =
                data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (r != null && !r.isEmpty()) handle(r.get(0));
    }

    private void handle(String text) {
        String c = text.toLowerCase();
        if (c.contains("alarm") || c.contains("अलार्म")) setAlarm(c);
        else if (c.contains("youtube") || c.contains("यूट्यूब"))
            open("YouTube", "com.google.android.youtube", "https://youtube.com");
        else if (c.contains("instagram") || c.contains("इंस्टाग्राम"))
            open("Instagram", "com.instagram.android", "https://instagram.com");
        else if (c.contains("spotify") || c.contains("स्पॉटिफाई"))
            open("Spotify", "com.spotify.music", "https://open.spotify.com");
        else if (c.contains("whatsapp") || c.contains("व्हाट्सएप"))
            open("WhatsApp", "com.whatsapp", "https://wa.me");
        else sendToPage(text);
    }

    private void open(String name, String pkg, String url) {
        say(name + " khol raha hoon");
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startActivity(i);
    }

    private void setAlarm(String c) {
        Matcher m = Pattern.compile("(\\d{1,2})(?:[:. ](\\d{2}))?").matcher(c);
        if (!m.find()) {
            say("Time bhi boliye");
            return;
        }
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        boolean pm = c.matches(".*(p\\.?m|shaam|sham|raat|dopahar|शाम|रात|दोपहर).*");
        boolean am = c.matches(".*(a\\.m|\\bam\\b|subah|सुबह).*");
        if (pm && h < 12) h += 12;
        if (am && h == 12) h = 0;
        if (h > 23 || min > 59) {
            say("Time samajh nahi aaya");
            return;
        }
        Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, h)
                .putExtra(AlarmClock.EXTRA_MINUTES, min);
        try {
            startActivity(i);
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

    private void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_LONG).show();
        speak(s);
    }
}
