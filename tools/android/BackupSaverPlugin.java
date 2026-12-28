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
            call.reject("ط§ط·ظ„ط§ط¹ط§طھ ظپط§غŒظ„ ط¨ط±ط§غŒ ط°ط®غŒط±ظ‡ ع©ط§ظ…ظ„ ظ†غŒط³طھ");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_TITLE, name);
        try {
            startActivityForResult(call, intent, "saveResult");
        } catch (Exception e) {
            call.reject("ظ¾ظ†ط¬ط±ظ‡ ط§ظ†طھط®ط§ط¨ ظ…ط­ظ„ ط°ط®غŒط±ظ‡ ط¨ط§ط² ظ†ط´ط¯: " + e.getMessage(), e);
        }
    }

    @ActivityCallback
    private void saveResult(PluginCall call, ActivityResult result) {
        if (call == null) return;
        if (result == null || result.getResultCode() != Activity.RESULT_OK || result.getData() == null || result.getData().getData() == null) {
            call.reject("ط§ظ†طھط®ط§ط¨ ظ…ط­ظ„ ط°ط®غŒط±ظ‡ ظ„ط؛ظˆ ط´ط¯ط› ط¨ط±ظ†ط§ظ…ظ‡ ط¨ط§ط² ظ…غŒâ€Œظ…ط§ظ†ط¯");
            return;
        }
        Uri uri = result.getData().getData();
        try {
            String encoded = call.getString("dataBase64");
            if (encoded == null || encoded.isEmpty()) throw new Exception("ظ…ط­طھظˆط§غŒ ظپط§غŒظ„ ظ¾ط´طھغŒط¨ط§ظ† ط®ط§ظ„غŒ ط§ط³طھ");
            int comma = encoded.indexOf(',');
            if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new Exception("ط§ظ…ع©ط§ظ† ظ†ظˆط´طھظ† ط¯ط± ظ…ط­ظ„ ط§ظ†طھط®ط§ط¨â€Œط´ط¯ظ‡ ظˆط¬ظˆط¯ ظ†ط¯ط§ط±ط¯");
                out.write(bytes);
                out.flush();
            }
            JSObject ret = new JSObject();
            ret.put("saved", true);
            ret.put("bytesWritten", bytes.length);
            call.resolve(ret);
        } catch (Exception e) {
            call.reject("ط°ط®غŒط±ظ‡ ظپط§غŒظ„ ط§ظ†ط¬ط§ظ… ظ†ط´ط¯ط› ط¨ط±ظ†ط§ظ…ظ‡ ط¨ط§ط² ظ…غŒâ€Œظ…ط§ظ†ط¯: " + e.getMessage(), e);
        }
    }



    @PluginMethod
    public void shareFile(PluginCall call) {
        String name = call.getString("name", "hesab-family-file");
        String mime = call.getString("mimeType", "application/octet-stream");
        String encoded = call.getString("dataBase64");
        if (encoded == null || encoded.trim().isEmpty()) { call.reject("ظ…ط­طھظˆط§غŒ ظپط§غŒظ„ ط¨ط±ط§غŒ ط§ط´طھط±ط§ع©â€Œع¯ط°ط§ط±غŒ ط®ط§ظ„غŒ ط§ط³طھ"); return; }
        java.io.File shareDir = new java.io.File(getContext().getCacheDir(), "shared-files");
        java.io.File file = null;
        try {
            if (!shareDir.exists() && !shareDir.mkdirs()) throw new Exception("ظ¾ظˆط´ظ‡ ظ…ظˆظ‚طھ ط§ط´طھط±ط§ع©â€Œع¯ط°ط§ط±غŒ ط³ط§ط®طھظ‡ ظ†ط´ط¯");
            String safeName = name.replaceAll("[^A-Za-z0-9._-]", "_");
            if (safeName.isEmpty()) safeName = "hesab-family-file";
            file = new java.io.File(shareDir, System.currentTimeMillis() + "-" + safeName);
            int comma = encoded.indexOf(',');
            if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            if (bytes.length == 0) throw new Exception("ظپط§غŒظ„ ط®ط§ظ„غŒ ط§ط³طھ");
            try (OutputStream out = new java.io.FileOutputStream(file)) { out.write(bytes); out.flush(); }
            Uri contentUri = androidx.core.content.FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType(mime);
            send.putExtra(Intent.EXTRA_STREAM, contentUri);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(send, call.getString("title", "ط§ط´طھط±ط§ع©â€Œع¯ط°ط§ط±غŒ ط¨ط§"));
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
            JSObject ret = new JSObject(); ret.put("chooserOpened", true); ret.put("bytes", bytes.length); call.resolve(ret);
        } catch (Exception e) {
            if (file != null && file.exists()) { try { file.delete(); } catch (Exception ignored) {} }
            call.reject("ط¨ط§ط²ع©ط±ط¯ظ† ط§ط´طھط±ط§ع©â€Œع¯ط°ط§ط±غŒ ظپط§غŒظ„ ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void shareText(PluginCall call) {
        String text = call.getString("text", "");
        if (text.trim().isEmpty()) { call.reject("ظ…طھظ† ط¨ط±ط§غŒ ط§ط´طھط±ط§ع©â€Œع¯ط°ط§ط±غŒ ط®ط§ظ„غŒ ط§ط³طھ"); return; }
        try {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text);
            Intent chooser = Intent.createChooser(send, call.getString("title", "ط§ط´طھط±ط§ع©â€Œع¯ط°ط§ط±غŒ ط¨ط§"));
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(chooser);
            JSObject ret = new JSObject(); ret.put("chooserOpened", true); call.resolve(ret);
        } catch (Exception e) { call.reject("ط¨ط§ط²ع©ط±ط¯ظ† ط§ط´طھط±ط§ع©â€Œع¯ط°ط§ط±غŒ ظ…طھظ† ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯: " + e.getMessage(), e); }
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
            call.reject("ط¨ط±ط§غŒ ط°ط®غŒط±ظ‡ ظ…ط³طھظ‚غŒظ… طھطµظˆغŒط±طŒ ط§ط¬ط§ط²ظ‡ ط¯ط³طھط±ط³غŒ ظ†ظˆط´طھظ† ط¯ط± ع¯ط§ظ„ط±غŒ ظ„ط§ط²ظ… ط§ط³طھ");
            return;
        }
        saveImageToGalleryNow(call);
    }

    private void saveImageToGalleryNow(PluginCall call) {
        String name = call.getString("name", "hesab-family-image.png");
        String mime = call.getString("mimeType", "image/png");
        String encoded = call.getString("dataBase64");
        if (encoded == null || encoded.trim().isEmpty()) { call.reject("ظ…ط­طھظˆط§غŒ طھطµظˆغŒط± ط®ط§ظ„غŒ ط§ط³طھ"); return; }
        Uri uri = null;
        try {
            int comma = encoded.indexOf(',');
            if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            if (bytes.length == 0) throw new Exception("ظپط§غŒظ„ طھطµظˆغŒط± ط®ط§ظ„غŒ ط§ط³طھ");
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            values.put(MediaStore.Images.Media.MIME_TYPE, mime);
            if (Build.VERSION.SDK_INT >= 29) {
                values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/HesabFamily");
                values.put(MediaStore.Images.Media.IS_PENDING, 1);
            }
            uri = getContext().getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new Exception("ع¯ط§ظ„ط±غŒ ط§ط¬ط§ط²ظ‡ ط§غŒط¬ط§ط¯ طھطµظˆغŒط± ط±ط§ ظ†ط¯ط§ط¯");
            try (OutputStream out = getContext().getContentResolver().openOutputStream(uri, "w")) {
                if (out == null) throw new Exception("ط§ظ…ع©ط§ظ† ظ†ظˆط´طھظ† طھطµظˆغŒط± ط¯ط± ع¯ط§ظ„ط±غŒ ظˆط¬ظˆط¯ ظ†ط¯ط§ط±ط¯");
                out.write(bytes); out.flush();
            }
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues done = new ContentValues(); done.put(MediaStore.Images.Media.IS_PENDING, 0);
                getContext().getContentResolver().update(uri, done, null, null);
            }
            JSObject ret = new JSObject(); ret.put("saved", true); ret.put("uri", uri.toString()); ret.put("bytesWritten", bytes.length); call.resolve(ret);
        } catch (Exception e) {
            if (uri != null) { try { getContext().getContentResolver().delete(uri, null, null); } catch (Exception ignored) {} }
            call.reject("ط°ط®غŒط±ظ‡ طھطµظˆغŒط± ط¯ط± ع¯ط§ظ„ط±غŒ ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯: " + e.getMessage(), e);
        }
    }

    @PluginMethod
    public void selectAutoBackupFolder(PluginCall call) {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try { startActivityForResult(call, intent, "autoBackupFolderResult"); }
        catch (Exception e) { call.reject("ط§ظ†طھط®ط§ط¨ ظ¾ظˆط´ظ‡ ظ¾ط´طھغŒط¨ط§ظ† ط®ظˆط¯ع©ط§ط± ظ…ظ…ع©ظ† ظ†ط´ط¯: " + e.getMessage(), e); }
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
        } catch (Exception e) { call.reject("ط¯ط³طھط±ط³غŒ ظ¾ط§غŒط¯ط§ط± ط¨ظ‡ ظ¾ظˆط´ظ‡ ط°ط®غŒط±ظ‡ ظ†ط´ط¯: " + e.getMessage(), e); }
    }

    @PluginMethod
    public void saveAutoBackup(PluginCall call) {
        String name = call.getString("name");
        String encoded = call.getString("dataBase64");
        if (name == null || name.trim().isEmpty() || encoded == null || encoded.isEmpty()) { call.reject("ط§ط·ظ„ط§ط¹ط§طھ ظ¾ط´طھغŒط¨ط§ظ† ط®ظˆط¯ع©ط§ط± ظ†ط§ظ‚طµ ط§ط³طھ"); return; }
        try {
            SharedPreferences prefs = getContext().getSharedPreferences("family_auto_backup", 0);
            String tree = prefs.getString("tree_uri", null);
            if (tree == null) { call.reject("ط§ط¨طھط¯ط§ ظ¾ظˆط´ظ‡ ظ¾ط´طھغŒط¨ط§ظ† ط®ظˆط¯ع©ط§ط± ط±ط§ ط§ظ†طھط®ط§ط¨ ع©ظ†غŒط¯"); return; }
            Uri treeUri = Uri.parse(tree);
            String mime = "application/json";
            Uri fileUri = DocumentsContract.createDocument(getContext().getContentResolver(), treeUri, mime, name);
            if (fileUri == null) throw new Exception("ط³ط§ط®طھ ظپط§غŒظ„ ط¯ط± ظ¾ظˆط´ظ‡ ط§ظ†طھط®ط§ط¨غŒ ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯");
            int comma = encoded.indexOf(','); if (encoded.startsWith("data:") && comma >= 0) encoded = encoded.substring(comma + 1);
            byte[] bytes = Base64.decode(encoded, Base64.DEFAULT);
            try (OutputStream out = getContext().getContentResolver().openOutputStream(fileUri, "w")) {
                if (out == null) throw new Exception("ظ¾ظˆط´ظ‡ ط§ظ†طھط®ط§ط¨غŒ ظ‚ط§ط¨ظ„ ظ†ظˆط´طھظ† ظ†غŒط³طھ"); out.write(bytes); out.flush();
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
        } catch (Exception e) { call.reject("ط°ط®غŒط±ظ‡ ظ¾ط´طھغŒط¨ط§ظ† ط®ظˆط¯ع©ط§ط± ظ†ط§ظ…ظˆظپظ‚ ط¨ظˆط¯: " + e.getMessage(), e); }
    }

    @PluginMethod
    public void exitApp(PluginCall call) {
        Activity activity = getActivity();
        if (activity == null) {
            call.reject("ط§ظ…ع©ط§ظ† ط®ط±ظˆط¬ ط§ظ…ظ† ط§ط² ط¨ط±ظ†ط§ظ…ظ‡ ظˆط¬ظˆط¯ ظ†ط¯ط§ط±ط¯");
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
