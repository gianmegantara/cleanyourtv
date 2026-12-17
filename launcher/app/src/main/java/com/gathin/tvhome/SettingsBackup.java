package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * Backup / restore of the choices made on the TV (launcher_settings: language, weather, stats, screensaver, layout,
 * remote-free settings such as release_tiles). The file lives next to config.json in the launcher's external files
 * directory ({@code /sdcard/Android/data/com.gathin.tvhome/files/launcher_settings_backup.json}) so it can be kept
 * with adb or a file manager and restored after a reset or on another TV. Every value carries its type so ints,
 * longs, floats, booleans and strings come back as the same SharedPreferences type.
 */
final class SettingsBackup {
    static final String FILE_NAME = "launcher_settings_backup.json";

    private SettingsBackup() {
    }

    /** The backup file, or null when external storage is unavailable. */
    static File file(Context context) {
        File dir = Config.dir(context);
        return dir == null ? null : new File(dir, FILE_NAME);
    }

    /** Writes every supported launcher_settings value to the backup file; false on any I/O error. */
    static boolean export(Context context) {
        File out = file(context);
        if (out == null) return false;
        try {
            File parent = out.getParentFile();
            if (parent != null && !parent.isDirectory() && !parent.mkdirs()) return false;
            JSONObject values = new JSONObject();
            for (Map.Entry<String, ?> entry : preferences(context).getAll().entrySet()) {
                Object value = entry.getValue();
                JSONObject item = new JSONObject();
                if (value instanceof Boolean) {
                    item.put("type", "bool").put("value", value);
                } else if (value instanceof Integer) {
                    item.put("type", "int").put("value", value);
                } else if (value instanceof Long) {
                    item.put("type", "long").put("value", value);
                } else if (value instanceof Float) {
                    item.put("type", "float").put("value", ((Float) value).doubleValue());
                } else if (value instanceof String) {
                    item.put("type", "string").put("value", value);
                } else {
                    continue;
                }
                values.put(entry.getKey(), item);
            }
            JSONObject root = new JSONObject().put("version", 1).put("values", values);
            try (FileOutputStream stream = new FileOutputStream(out)) {
                stream.write(root.toString(2).getBytes(StandardCharsets.UTF_8));
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Replaces the on-TV choices with the backup file's values. Returns how many values were restored, or -1 when
     * the file is missing, unreadable or not a backup object.
     */
    static int restore(Context context) {
        File in = file(context);
        if (in == null || !in.isFile()) return -1;
        try {
            byte[] bytes = new byte[(int) Math.min(in.length(), 256 * 1024)];
            int read = 0;
            try (FileInputStream stream = new FileInputStream(in)) {
                int n;
                while (read < bytes.length && (n = stream.read(bytes, read, bytes.length - read)) > 0) read += n;
            }
            JSONObject root = new JSONObject(new String(bytes, 0, read, StandardCharsets.UTF_8));
            JSONObject values = root.optJSONObject("values");
            if (values == null) return -1;
            SharedPreferences.Editor edit = preferences(context).edit().clear();
            int count = 0;
            java.util.Iterator<String> keys = values.keys();
            while (keys.hasNext()) {
                String key = keys.next();
                JSONObject item = values.optJSONObject(key);
                if (item == null) continue;
                String type = item.optString("type", "");
                switch (type) {
                    case "bool": edit.putBoolean(key, item.optBoolean("value")); count++; break;
                    case "int": edit.putInt(key, item.optInt("value")); count++; break;
                    case "long": edit.putLong(key, item.optLong("value")); count++; break;
                    case "float": edit.putFloat(key, (float) item.optDouble("value")); count++; break;
                    case "string": edit.putString(key, item.optString("value")); count++; break;
                    default: break;
                }
            }
            edit.commit();
            return count;
        } catch (JSONException | RuntimeException | java.io.IOException e) {
            return -1;
        }
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(Config.SETTINGS_NAME, Context.MODE_PRIVATE);
    }
}
