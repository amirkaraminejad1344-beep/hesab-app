package ir.hesabkhanevade.app;

import android.app.Activity;
import android.content.Intent;
import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.DocumentsContract;
import android.net.Uri;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.OutputStream;

@CapacitorPlugin(name = "BackupSaver")
public class BackupSaverPlugin extends Plugin {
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
        try {
            startActivityForResult(call, intent, "saveResult");
        } catch (Exception e) {
            call.reject("پنجره انتخاب محل ذخیره باز نشد: " + e.getMessage(), e);
        }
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
            String encoded = call.getString("dataBase64");
            if (encoded == null || encoded.isEmpty()) throw new Exception("محتوای فایل پشتیبان خالی است");
            int comma = encoded.indexOf(',');
            if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new Exception("امکان نوشتن در محل انتخاب‌شده وجود ندارد");
                out.write(bytes);
                out.flush();
            }
            JSObject ret = new JSObject();
            ret.put("saved", true);
            ret.put("bytesWritten", bytes.length);
            call.resolve(ret);
        } catch (Exception e) {
            call.reject("ذخیره فایل انجام نشد؛ برنامه باز می‌ماند: " + e.getMessage(), e);
        }
    }


    @PluginMethod
    public void selectAutoBackupFolder(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(call, intent, "autoBackupFolderResult"); }
        catch (Exception e) { call.reject("انتخاب پوشه پشتیبان خودکار ممکن نشد: " + e.getMessage(), e); }
    }

    @ActivityCallback
    private void autoBackupFolderResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result == null || result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            JSObject ret = new JSObject(); ret.put("selected", false); ret.put("canceled", true); call.resolve(ret); return;
        }
        Uri uri = result.getData().getData();
        try {
            int flags = result.getData().getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            getContext().getContentResolver().takePersistableUriPermission(uri, flags);
            getContext().getSharedPreferences("family_auto_backup", 0).edit().putString("tree_uri", uri.toString()).apply();
            JSObject ret = new JSObject(); ret.put("selected", true); call.resolve(ret);
        } catch (Exception e) { call.reject("دسترسی پایدار به پوشه ذخیره نشد: " + e.getMessage(), e); }
    }

    @PluginMethod
    public void saveAutoBackup(PluginCall call) {
        String name = call.getString("name");
        String encoded = call.getString("dataBase64");
        if (name == null || name.trim().isEmpty() || encoded == null || encoded.isEmpty()) { call.reject("اطلاعات پشتیبان خودکار ناقص است"); return; }
        try {
            SharedPreferences prefs = getContext().getSharedPreferences("family_auto_backup", 0);
            String tree = prefs.getString("tree_uri", null);
            if (tree == null) { call.reject("ابتدا پوشه پشتیبان خودکار را انتخاب کنید"); return; }
            Uri treeUri = Uri.parse(tree);
            String mime = "application/json";
            Uri fileUri = DocumentsContract.createDocument(getContext().getContentResolver(), treeUri, mime, name);
            if (fileUri == null) throw new Exception("ساخت فایل در پوشه انتخابی ناموفق بود");
            int comma = encoded.indexOf(','); if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            try (OutputStream out = getContext().getContentResolver().openOutputStream(fileUri, "w")) {
                if (out == null) throw new Exception("پوشه انتخابی قابل نوشتن نیست"); out.write(bytes); out.flush();
            }
            // Keep only the three newest automatic backups created by this app.
            try {
                Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri));
                Cursor cursor = getContext().getContentResolver().query(children, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
                java.util.ArrayList<String[]> found = new java.util.ArrayList<>();
                if (cursor != null) { while(cursor.moveToNext()) { String nm=cursor.getString(1); if(nm != null && nm.startsWith("family-auto-backup-") && nm.endsWith(".json")) found.add(new String[]{cursor.getString(0),nm}); } cursor.close(); }
                java.util.Collections.sort(found, (a,b) -> b[1].compareTo(a[1]));
                for(int i=3;i<found.size();i++) { try{ DocumentsContract.deleteDocument(getContext().getContentResolver(), DocumentsContract.buildDocumentUriUsingTree(treeUri, found.get(i)[0])); }catch(Exception ignored){} }
            } catch(Exception ignored) {}
            JSObject ret = new JSObject(); ret.put("saved", true); ret.put("bytesWritten", bytes.length); call.resolve(ret);
        } catch (Exception e) { call.reject("ذخیره پشتیبان خودکار ناموفق بود: " + e.getMessage(), e); }
    }

    @PluginMethod
    public void exitApp(PluginCall call) {
        Activity activity = getActivity();
        if (activity == null) {
            call.reject("امکان خروج امن از برنامه وجود ندارد");
            return;
        }
        activity.runOnUiThread(() -> {
            call.resolve();
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                activity.finishAndRemoveTask();
            } else {
                activity.finish();
            }
        });
    }
}
