package pl.oskar.kobrasleep;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String PREFS = "kobra_sleep";
    private static final String KEY_IP = "printer_ip";
    private static final String DEFAULT_IP = "100.78.76.74";
    private static final int PORT = 7130;

    private EditText ipField;
    private TextView statusView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String savedIp = prefs.getString(KEY_IP, DEFAULT_IP);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(64, 96, 64, 64);
        root.setBackgroundColor(Color.parseColor("#0B1220"));

        TextView title = new TextView(this);
        title.setText("🖨️ Kobra Sleep");
        title.setTextSize(32);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Anycubic Kobra 3 V2 — sleep and wake over IP");
        subtitle.setTextSize(15);
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, 16, 0, 48);
        root.addView(subtitle);

        TextView ipLabel = new TextView(this);
        ipLabel.setText("Printer IP address:");
        ipLabel.setTextColor(Color.WHITE);
        ipLabel.setTextSize(16);
        root.addView(ipLabel);

        ipField = new EditText(this);
        ipField.setText(savedIp);
        ipField.setHint(DEFAULT_IP);
        ipField.setInputType(InputType.TYPE_CLASS_TEXT);
        ipField.setTextColor(Color.WHITE);
        ipField.setHintTextColor(Color.parseColor("#64748B"));
        ipField.setTextSize(20);
        root.addView(ipField);

        statusView = new TextView(this);
        statusView.setText("State: checking…");
        statusView.setTextSize(20);
        statusView.setTextColor(Color.WHITE);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(0, 48, 0, 32);
        root.addView(statusView);

        Button wake = new Button(this);
        wake.setText("☀️ Wake up (wake_on)");
        wake.setTextSize(20);
        wake.setOnClickListener(v -> sendCommand("wake_on", "Waking up the printer…"));
        root.addView(wake);

        Button sleep = new Button(this);
        sleep.setText("🌙 Put to sleep (sleep_off)");
        sleep.setTextSize(20);
        sleep.setOnClickListener(v -> sendCommand("sleep_off", "Putting the printer to sleep…"));
        root.addView(sleep);

        Button refresh = new Button(this);
        refresh.setText("🔄 Check status");
        refresh.setTextSize(17);
        refresh.setOnClickListener(v -> refreshStatus());
        root.addView(refresh);

        TextView note = new TextView(this);
        note.setText("The phone must be on the same Wi-Fi network as the printer or connected to Tailscale. "
                + "This is sleep, not power-off — a printer switched off at the power switch will not wake up over IP.");
        note.setTextSize(13);
        note.setTextColor(Color.parseColor("#94A3B8"));
        note.setGravity(Gravity.CENTER);
        note.setPadding(0, 48, 0, 0);
        root.addView(note);

        setContentView(root);
        refreshStatus();
    }

    private String printerIp() {
        String ip = ipField.getText().toString().trim();
        if (ip.isEmpty()) ip = DEFAULT_IP;
        // accept pasted URLs like http://100.78.76.74:7130/
        ip = ip.replaceFirst("^https?://", "");
        int slash = ip.indexOf('/');
        if (slash >= 0) ip = ip.substring(0, slash);
        int colon = ip.indexOf(':');
        if (colon >= 0) ip = ip.substring(0, colon);
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_IP, ip).apply();
        return ip;
    }

    private String baseUrl() {
        return "http://" + printerIp() + ":" + PORT;
    }

    private void setStatus(String text) {
        runOnUiThread(() -> statusView.setText(text));
    }

    private void toast(String text) {
        runOnUiThread(() -> Toast.makeText(this, text, Toast.LENGTH_LONG).show());
    }

    private String http(String method, String path) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl() + path).openConnection();
        conn.setRequestMethod(method);
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(6000);
        if ("POST".equals(method)) {
            conn.setDoOutput(true);
            conn.getOutputStream().write(new byte[0]);
        }
        int code = conn.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
                code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream(),
                StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();
        if (code < 200 || code >= 300) throw new Exception("HTTP " + code + ": " + sb);
        return sb.toString();
    }

    private void showStateFromJson(String json) {
        if (json.contains("\"sleep\"")) {
            setStatus("State: asleep 🌙");
        } else if (json.contains("\"awake\"")) {
            setStatus("State: awake ☀️");
        } else {
            setStatus("State: " + json);
        }
    }

    private void refreshStatus() {
        setStatus("State: checking…");
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                showStateFromJson(http("GET", "/status"));
            } catch (Exception e) {
                setStatus("No connection to the printer ❌\nCheck the IP and whether the printer is on.");
            }
        });
    }

    private void sendCommand(String command, String busyText) {
        setStatus(busyText);
        Executors.newSingleThreadExecutor().execute(() -> {
            try {
                String result = http("POST", "/" + command);
                showStateFromJson(result);
                toast("wake_on".equals(command) ? "Printer awake ☀️" : "Printer asleep 🌙");
            } catch (Exception e) {
                setStatus("Failed to send the command ❌\nCheck the IP and whether the printer is on.");
                toast("Printer connection error");
            }
        });
    }
}
