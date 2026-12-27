package com.jarvis.app;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.AlarmClock;
import android.speech.RecognizerIntent;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Toast;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setWebViewClient(new WebViewClient());
        web.loadUrl("https://dassuryapratap5-rgb.github.io/Jarvis-/");
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        Button mic = new Button(this);
        mic.setText("BOLIYE");
        mic.setOnClickListener(v -> listen());
        root.addView(mic);
        setContentView(root);
    }

    private void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN");
        try {
            startActivityForResult(i, 1);
        } catch (Exception e) {
            toast("Voice input nahi mila");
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
        if (c.contains("alarm")) setAlarm(c);
        else if (c.contains("youtube"))
            open("com.google.android.youtube", "https://youtube.com");
        else if (c.contains("instagram"))
            open("com.instagram.android", "https://instagram.com");
        else if (c.contains("spotify"))
            open("com.spotify.music", "https://open.spotify.com");
        else if (c.contains("whatsapp"))
            open("com.whatsapp", "https://wa.me");
        else sendToPage(text);
    }

    private void open(String pkg, String url) {
        Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
        if (i == null) i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
        startActivity(i);
    }

    // Jaise: "7:30 baje alarm lagao", "shaam 6 baje alarm"
    private void setAlarm(String c) {
        Matcher m = Pattern.compile("(\\d{1,2})(?:[:. ](\\d{2}))?").matcher(c);
        if (!m.find()) {
            toast("Time bhi boliye");
            return;
        }
        int h = Integer.parseInt(m.group(1));
        int min = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
        boolean pm = c.matches(".*(p\\.?m|shaam|sham|raat|dopahar).*");
        boolean am = c.matches(".*(a\\.m|\\bam\\b|subah).*");
        if (pm && h < 12) h += 12;
        if (am && h == 12) h = 0;
        if (c.contains("raat") && h == 24) h = 0;
        if (h > 23 || min > 59) {
            toast("Time samajh nahi aaya");
            return;
        }
        Intent i = new Intent(AlarmClock.ACTION_SET_ALARM)
                .putExtra(AlarmClock.EXTRA_HOUR, h)
                .putExtra(AlarmClock.EXTRA_MINUTES, min);
        try {
            startActivity(i);
        } catch (Exception e) {
            toast("Clock app nahi mila");
        }
    }

    // Baaki sawaal aapke web Jarvis ko bheje jaate hain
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
}
