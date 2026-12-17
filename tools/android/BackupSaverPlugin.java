package ir.hesabkhanevade.app;

import android.app.Activity;
import android.content.Intent;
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
