package ir.hesabkhanevade.app;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import androidx.documentfile.provider.DocumentFile;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@CapacitorPlugin(name = "BackupSaver")
public class BackupSaverPlugin extends Plugin {
    private static final String PREFS = "FamilyAccountingBackup";
    private static final String TREE_URI = "autoBackupTreeUri";

    @PluginMethod
    public void saveFile(PluginCall call) {
        String name = call.getString("name");
        String mimeType = call.getString("mimeType", "application/octet-stream");
        String dataBase64 = call.getString("dataBase64");
        if (name == null || name.trim().isEmpty() || dataBase64 == null || dataBase64.isEmpty()) {
            call.reject("اطلاعات فایل برای ذخیره کامل نیست");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try { startActivityForResult(call, intent, "saveResult"); }
        catch (Exception e) { call.reject("پنجره انتخاب محل ذخیره باز نشد: " + e.getMessage(), e); }
    }

    @ActivityCallback
    private void saveResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result == null || result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            call.reject("انتخاب محل ذخیره لغو شد؛ برنامه باز می‌ماند");
            return;
        }
        Uri uri = result.getData().getData();
        try {
            byte[] bytes = decode(call.getString("dataBase64"));
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new Exception("امکان نوشتن در محل انتخاب‌شده وجود ندارد");
                out.write(bytes); out.flush();
            }
            JSObject ret = new JSObject(); ret.put("saved", true); ret.put("bytesWritten", bytes.length); call.resolve(ret);
        } catch (Exception e) { call.reject("ذخیره فایل انجام نشد؛ برنامه باز می‌ماند: " + e.getMessage(), e); }
    }

    @PluginMethod
    public void chooseAutoBackupFolder(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(call, intent, "autoFolderResult"); }
        catch (Exception e) { call.reject("انتخاب پوشه پشتیبان ممکن نشد: " + e.getMessage(), e); }
    }

    @ActivityCallback
    private void autoFolderResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result == null || result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            JSObject canceled = new JSObject(); canceled.put("selected", false); canceled.put("canceled", true); call.resolve(canceled); return;
        }
        Uri treeUri = result.getData().getData();
        try {
            int flags = result.getData().getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getContext().getContentResolver().takePersistableUriPermission(treeUri, flags);
            getContext().getSharedPreferences(PREFS, 0).edit().putString(TREE_URI, treeUri.toString()).apply();
            JSObject ret = new JSObject(); ret.put("selected", true); ret.put("folder", "پوشه انتخاب‌شده در دستگاه"); call.resolve(ret);
        } catch (Exception e) { call.reject("دسترسی پایدار به پوشه ذخیره نشد: " + e.getMessage(), e); }
    }

    @PluginMethod
    public void getAutoBackupFolder(PluginCall call) {
        String uri = getContext().getSharedPreferences(PREFS, 0).getString(TREE_URI, "");
        JSObject ret = new JSObject(); ret.put("selected", uri != null && !uri.isEmpty());
        ret.put("folder", uri == null || uri.isEmpty() ? "" : "پوشه انتخاب‌شده در دستگاه"); call.resolve(ret);
    }

    @PluginMethod
    public void saveAutoBackup(PluginCall call) {
        String name = call.getString("name");
        String mimeType = call.getString("mimeType", "application/json");
        String encoded = call.getString("dataBase64");
        if (name == null || name.trim().isEmpty() || encoded == null || encoded.isEmpty()) { call.reject("اطلاعات پشتیبان خودکار ناقص است"); return; }
        String uriText = getContext().getSharedPreferences(PREFS, 0).getString(TREE_URI, "");
        if (uriText == null || uriText.isEmpty()) { JSObject ret = new JSObject(); ret.put("saved", false); ret.put("needsFolder", true); call.resolve(ret); return; }
        try {
            Uri treeUri = Uri.parse(uriText);
            DocumentFile root = DocumentFile.fromTreeUri(getContext(), treeUri);
            if (root == null || !root.canWrite()) throw new Exception("پوشه انتخاب‌شده در دسترس نوشتن نیست");
            DocumentFile existing = root.findFile(name);
            if (existing != null) existing.delete();
            DocumentFile target = root.createFile(mimeType, name);
            if (target == null) throw new Exception("ساخت فایل پشتیبان ممکن نشد");
            byte[] bytes = decode(encoded);
            try (OutputStream out = getContext().getContentResolver().openOutputStream(target.getUri(), "w")) {
                if (out == null) throw new Exception("بازکردن فایل برای نوشتن ممکن نشد");
                out.write(bytes); out.flush();
            }
            pruneAutoBackups(root, target.getName());
            JSObject ret = new JSObject(); ret.put("saved", true); ret.put("bytesWritten", bytes.length); call.resolve(ret);
        } catch (Exception e) { call.reject("ذخیره خودکار ناموفق بود: " + e.getMessage(), e); }
    }

    private void pruneAutoBackups(DocumentFile root, String keepName) {
        try {
            List<DocumentFile> files = new ArrayList<>();
            for (DocumentFile f : root.listFiles()) {
                String n = f.getName();
                if (f.isFile() && n != null && n.startsWith("family-auto-backup-") && n.endsWith(".json")) files.add(f);
            }
            Collections.sort(files, (a, b) -> String.valueOf(a.getName()).compareTo(String.valueOf(b.getName())));
            while (files.size() > 3) { DocumentFile old = files.remove(0); if (!keepName.equals(old.getName())) old.delete(); }
        } catch (Exception ignored) { }
    }

    private byte[] decode(String encoded) throws Exception {
        if (encoded == null || encoded.isEmpty()) throw new Exception("محتوای فایل خالی است");
        int comma = encoded.indexOf(',');
        if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
        return Base64.decode(encoded, Base64.DEFAULT);
    }

    @PluginMethod
    public void exitApp(PluginCall call) {
        Activity activity = getActivity();
        if (activity == null) { call.reject("امکان خروج امن از برنامه وجود ندارد"); return; }
        activity.runOnUiThread(() -> {
            call.resolve();
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) activity.finishAndRemoveTask();
            else activity.finish();
        });
    }
}
