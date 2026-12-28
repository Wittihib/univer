package de.flowwer.uebersicht;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Liest das OData-Reporting von FLOWWER (ausschließlich GET). Ohne Android-Abhängigkeiten. */
final class Flowwer {
    private static final int MAX_PAGES = 40; // Seiten zu 5.000 Zeilen

    /** Holt alle Seiten und liefert nur ungestartete ("u") und in Bearbeitung befindliche ("b") Dokumente. */
    static JSONArray load(String base, String token, String company) throws IOException, JSONException {
        JSONArray out = new JSONArray();
        List<String> seen = new ArrayList<String>();
        String url = base + "/odata/reporting/Documents";
        for (int page = 0; url != null; page++) {
            if (page >= MAX_PAGES) throw new IOException("Zu viele Dokumente (mehr als " + MAX_PAGES + " Seiten)");
            JSONObject body = new JSONObject(get(url, token));
            collect(body.getJSONArray("value"), company, out, seen);
            url = body.isNull("@odata.nextLink") ? null : new URL(new URL(url), body.getString("@odata.nextLink")).toString();
            // Der Token geht nie an eine andere Adresse.
            if (url != null && !url.startsWith(base + "/")) throw new IOException("Unerwartete Folgeadresse");
        }
        if (out.length() == 0 && !seen.isEmpty()) {
            throw new IOException("Nichts Ungestartetes oder in Stufe gefunden. Vorhandene Status: " + seen);
        }
        return out;
    }

    private static String get(String url, String token) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setInstanceFollowRedirects(false);
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setRequestProperty("X-FLOWWER-ODataKey", token);
        c.setRequestProperty("Accept", "application/json");
        try {
            int code = c.getResponseCode();
            if (code == 401 || code == 403) throw new IOException("Token abgelehnt (HTTP " + code + "). Ist es ein OData-Token?");
            if (code != 200) throw new IOException("FLOWWER antwortet mit HTTP " + code);
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0; ) bytes.write(buffer, 0, n);
            in.close();
            return bytes.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    static String group(String status) {
        String s = status.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.equals("draft") || s.equals("ungestartet") || s.equals("unstarted")) return "u";
        return s.matches("(stage|stufe)[ _]?[1-5]") ? "b" : null;
    }

    private static String key(JSONObject row, String... patterns) {
        for (String p : patterns) {
            Pattern pattern = Pattern.compile(p, Pattern.CASE_INSENSITIVE);
            for (Iterator<?> it = row.keys(); it.hasNext(); ) {
                String k = (String) it.next();
                if (pattern.matcher(k).find()) return k;
            }
        }
        return null;
    }

    private static String text(JSONObject row, String key) {
        return key == null || row.isNull(key) ? "" : row.optString(key);
    }

    private static void collect(JSONArray rows, String company, JSONArray out, List<String> seen)
            throws IOException, JSONException {
        if (rows.length() == 0) return;
        JSONObject first = rows.getJSONObject(0);
        String status = key(first, "^(approval|freigabe)_?(state|status|stage)$", "(approval|freigabe|flow).*(state|status)$", "^(state|status)$");
        String flow = key(first, "^floww?_?name$", "^floww?$", "floww?.*name");
        String supplier = key(first, "^(supplier|lieferant)_?(name)?$", "(supplier|lieferant).*name");
        String firm = key(first, "^(company|unternehmen)_?(name)?$", "(company|unternehmen).*name");
        String number = key(first, "^(invoice|document|receipt)_?number$", "(nummer|number)$");
        String gross = key(first, "gross|brutto");
        String date = key(first, "(receipt|entry|incoming|eingang).*(date|datum)", "^eingang", "(document|invoice|beleg).*(date|datum)");
        String currency = key(first, "currency|w(ä|ae)hrung");
        if (status == null || flow == null || supplier == null || (!company.isEmpty() && firm == null)) {
            JSONArray names = first.names();
            throw new IOException("Unbekannte Spalten. Bitte diese Namen weitergeben: " + names);
        }
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            if (!company.isEmpty() && !text(row, firm).toLowerCase().contains(company.toLowerCase())) continue;
            String value = text(row, status);
            if (!seen.contains(value) && seen.size() < 12) seen.add(value);
            String group = group(value);
            if (group == null) continue;
            out.put(new JSONObject().put("g", group).put("flow", text(row, flow)).put("lieferant", text(row, supplier))
                    .put("datum", text(row, date)).put("nummer", text(row, number))
                    .put("betrag", gross == null ? 0 : row.optDouble(gross, 0)).put("waehrung", text(row, currency)));
        }
    }
}
