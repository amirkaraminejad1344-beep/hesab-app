# ذخیره گالری، اشتراک‌گذاری و زنگ یادآوری — نسخه ۵.۱.۶

- تصویر رسید تراکنش با Canvas به PNG تبدیل می‌شود.
- در Android، `BackupSaver.saveImageToGallery` از MediaStore استفاده می‌کند و URI ذخیره‌شده را برمی‌گرداند.
- فایل‌ها و متن‌ها از طریق FileProvider و Intent.ACTION_SEND به Sharesheet بومی Android فرستاده می‌شوند.
- انتخاب صدا با `RingtoneManager.ACTION_RINGTONE_PICKER` انجام و URI در SharedPreferences و تنظیمات برنامه نگهداری می‌شود.
- هشدار دقیق با AlarmManager زمان‌بندی و پس از reboot/package replacement بازیابی می‌شود.
- سرویس Foreground صدا را با MediaPlayer حلقه‌ای پخش می‌کند؛ ToneGenerator فقط fallback است.
- صفحه بومی ReminderActivity با Full-screen intent نمایش داده می‌شود. دکمه خاموش‌کردن صدا، صفحه را باز می‌گذارد؛ دکمه بستن، سرویس را متوقف و برنامه اصلی را باز می‌کند.
- Android 13+ مجوز اعلان، Android 12+ مجوز exact alarm و Android 14+ مجوز full-screen intent را ممکن است از کاربر بخواهد. محدودیت‌های سازنده و تنظیمات باتری/مزاحم‌نشو همچنان اثرگذارند.

## آزمون
آزمون‌های ایستا و اسکریپت آماده‌سازی Android انجام شده‌اند. در محیط تولید بسته، Android SDK و گوشی متصل در دسترس نبود؛ بنابراین کامپایل Gradle و آزمون واقعی دستگاه هنوز باید از طریق GitHub Actions و گوشی انجام شود.
