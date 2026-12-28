package de.flowwer.uebersicht;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import org.json.JSONObject;

/** Zeigt die lokale Oberfläche. Netzwerkzugriff nur in Flowwer.java, nur lesend. */
public class MainActivity extends Activity {
    private WebView web;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.setFitsSystemWindows(true);
        web.getSettings().setJavaScriptEnabled(true);
        // Nur die mitgelieferte Seite wird geladen. Der Token wird nie an sie zurückgegeben.
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public String config() throws org.json.JSONException {
                return new JSONObject().put("account", Sync.config(MainActivity.this).getString("account", ""))
                        .put("company", Sync.config(MainActivity.this).getString("company", ""))
                        .put("hasToken", !Sync.config(MainActivity.this).getString("token", "").isEmpty()).toString();
            }

            @JavascriptInterface
            public void save(String account, String token, String company) {
                android.content.SharedPreferences.Editor edit = Sync.config(MainActivity.this).edit();
                // Nur die Kennung, damit der Token ausschließlich an *.flowwer.de gehen kann.
                edit.putString("account", account.matches("[A-Za-z0-9-]+") ? account : "");
                edit.putString("company", company.trim());
                if (!token.trim().isEmpty()) edit.putString("token", token.trim());
                edit.apply();
                Sync.schedule(getApplicationContext());
                refresh();
            }

            @JavascriptInterface
            public void refresh() {
                new Thread() {
                    @Override
                    public void run() {
                        final String result = Sync.refresh(getApplicationContext());
                        web.post(new Runnable() {
                            @Override
                            public void run() {
                                web.evaluateJavascript("onData(" + result + ")", null);
                            }
                        });
                    }
                }.start();
            }
        }, "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }
}
