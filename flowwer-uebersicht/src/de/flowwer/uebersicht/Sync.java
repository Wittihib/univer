package de.flowwer.uebersicht;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;

/** Abruf im Hintergrund (ca. alle 30 Minuten) und Aufbereitung für App und Widget. */
public class Sync extends JobService {
    @Override
    public boolean onStartJob(final JobParameters params) {
        new Thread() {
            @Override
            public void run() {
                refresh(getApplicationContext());
                jobFinished(params, false);
            }
        }.start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return false;
    }

    static SharedPreferences config(Context c) {
        return c.getSharedPreferences("cfg", 0);
    }

    static void schedule(Context c) {
        JobScheduler jobs = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        for (JobInfo job : jobs.getAllPendingJobs()) if (job.getId() == 1) return;
        jobs.schedule(new JobInfo.Builder(1, new ComponentName(c, Sync.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(30 * 60 * 1000).build());
    }

    /** Liefert das Ergebnis als JSON für die Oberfläche und aktualisiert das Widget. */
    static synchronized String refresh(Context c) {
        String stand = new SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY).format(new Date());
        try {
            SharedPreferences cfg = config(c);
            String account = cfg.getString("account", ""), token = cfg.getString("token", "");
            if (account.isEmpty() || token.isEmpty()) return new JSONObject().put("error", "Bitte Zugang eintragen.").toString();
            JSONArray rows = Flowwer.load("https://" + account + ".flowwer.de", token, cfg.getString("company", ""));
            int open = 0, running = 0;
            Map<String, Integer> flows = new TreeMap<String, Integer>();
            for (int i = 0; i < rows.length(); i++) {
                JSONObject row = rows.getJSONObject(i);
                if (row.getString("g").equals("u")) {
                    open++;
                    continue;
                }
                running++;
                String flow = row.getString("flow").isEmpty() ? "(ohne Flow)" : row.getString("flow");
                flows.put(flow, flows.containsKey(flow) ? flows.get(flow) + 1 : 1);
            }
            List<Map.Entry<String, Integer>> sorted = new ArrayList<Map.Entry<String, Integer>>(flows.entrySet());
            Collections.sort(sorted, new java.util.Comparator<Map.Entry<String, Integer>>() {
                @Override
                public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                    return b.getValue() - a.getValue();
                }
            });
            StringBuilder lines = new StringBuilder();
            for (int i = 0; i < sorted.size(); i++) {
                if (i == 11 && sorted.size() > 12) {
                    lines.append("… ").append(sorted.size() - 11).append(" weitere Flows\n");
                    break;
                }
                lines.append(sorted.get(i).getValue()).append("×  ").append(sorted.get(i).getKey()).append('\n');
            }
            Widget.save(c, "Ungestartet: " + open + "\nIn Bearbeitung: " + running, lines + "Stand " + stand);
            return new JSONObject().put("rows", rows).put("stand", stand).toString();
        } catch (Exception e) {
            String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            Widget.error(c, "Abruf " + stand + " fehlgeschlagen");
            try {
                return new JSONObject().put("error", message).toString();
            } catch (org.json.JSONException impossible) {
                return "{}";
            }
        }
    }
}
