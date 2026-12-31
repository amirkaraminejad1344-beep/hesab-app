package ir.hesabkhanevade.app;

import android.app.Activity;
import android.content.Intent;
import android.content.ContentResolver;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.provider.DocumentsContract;
import android.provider.MediaStore;
import android.content.ContentValues;
import android.os.Environment;
import android.os.Build;
import android.net.Uri;
import android.util.Base64;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.io.OutputStream;

@CapacitorPlugin(name = "BackupSaver", permissions = { @Permission(alias = "gallery", strings = { android.Manifest.permission.WRITE_EXTERNAL_STORAGE }) })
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
    public void shareFile(PluginCall call) {
        String name = call.getString("name", "hesab-family-file");
        String mime = call.getString("mimeType", "application/octet-stream");
        String encoded = call.getString("dataBase64");
        if (encoded == null || encoded.trim().isEmpty()) { call.reject("محتوای فایل برای اشتراک‌گذاری خالی است"); return; }
        java.io.File shareDir = new java.io.File(getContext().getCacheDir(), "shared-files");
        java.io.File file = null;
        try {
            if (!shareDir.exists() && !shareDir.mkdirs()) throw new Exception("پوشه موقت اشتراک‌گذاری ساخته نشد");
            String safeName = name.replaceAll("[^A-Za-z0-9._-]", "_");
            if (safeName.isEmpty()) safeName = "hesab-family-file";
            file = new java.io.File(shareDir, System.currentTimeMillis() + "-" + safeName);
            int comma = encoded.indexOf(',');
            if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            if (bytes.length == 0) throw new Exception("فایل خالی است");
            try (OutputStream out = new java.io.FileOutputStream(file)) { out.write(bytes); out.flush(); }
            Uri contentUri = androidx.core.content.FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(mime);
            send.putExtra(Intent.EXTRA_STREAM, contentUri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(send, call.getString("title", "اشتراک‌گذاری با"));
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
            JSObject ret = new JSObject(); ret.put("chooserOpened", true); ret.put("bytes", bytes.length); call.resolve(ret);
        } catch (Exception e) {
            if (file != null && file.exists()) { try { file.delete(); } catch (Exception ignored) {} }
            call.reject("بازکردن اشتراک‌گذاری فایل ناموفق بود: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void shareText(PluginCall call) {
        String text = call.getString("text", "");
        if (text.trim().isEmpty()) { call.reject("متن برای اشتراک‌گذاری خالی است"); return; }
        try {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
            Intent chooser = Intent.createChooser(send, call.getString("title", "اشتراک‌گذاری با"));
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
            JSObject ret = new JSObject(); ret.put("chooserOpened", true); call.resolve(ret);
        } catch (Exception e) { call.reject("بازکردن اشتراک‌گذاری متن ناموفق بود: " + e.getMessage(), e); }
    }

    // Save a real PNG/JPEG directly into the public Pictures gallery via MediaStore.
    @PluginMethod
    public void saveImageToGallery(PluginCall call) {
        if (Build.VERSION.SDK_INT < 29 && getContext().checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissionForAlias("gallery", call, "galleryPermissionResult");
            return;
        }
        saveImageToGalleryNow(call);
    }

    @PermissionCallback
    private void galleryPermissionResult(PluginCall call) {
        if (call == null) return;
        if (Build.VERSION.SDK_INT < 29 && getContext().checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            call.reject("برای ذخیره مستقیم تصویر، اجازه دسترسی نوشتن در گالری لازم است");
            return;
        }
        saveImageToGalleryNow(call);
    }

    private void saveImageToGalleryNow(PluginCall call) {
        String name = call.getString("name", "hesab-family-image.png");
        String mime = call.getString("mimeType", "image/png");
        String encoded = call.getString("dataBase64");
        if (encoded == null || encoded.trim().isEmpty()) { call.reject("محتوای تصویر خالی است"); return; }
        Uri uri = null;
        try {
            int comma = encoded.indexOf(',');
            if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            if (bytes.length == 0) throw new Exception("فایل تصویر خالی است");
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Images.Media.MIME_TYPE, mime);
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/HesabFamily");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }
            uri = getContext().getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("گالری اجازه ایجاد تصویر را نداد");
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new Exception("امکان نوشتن تصویر در گالری وجود ندارد");
                out.write(bytes); out.flush();
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues done = new ContentValues(); done.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContext().getContentResolver().update(uri, done, null, null);
            }
            JSObject ret = new JSObject(); ret.put("saved", true); ret.put("uri", uri.toString()); ret.put("bytesWritten", bytes.length); call.resolve(ret);
        } catch (Exception e) {
            if (uri != null) { try { getContext().getContentResolver().delete(uri, null, null); } catch (Exception ignored) {} }
            call.reject("ذخیره تصویر در گالری ناموفق بود: " + e.getMessage(), e);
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
