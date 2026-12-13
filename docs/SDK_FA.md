# راهنمای توسعه‌دهندگان SADR Android SDK

توسعه‌دهنده: بهزاد عرفانیان | IPC v1

## نصب کتابخانه

ابتدا APK برنامه اصلی را روی صندوق نصب و سرویس ترازو را راه‌اندازی کنید. فایل AAR را در پوشه libs برنامه خود قرار دهید:

```kotlin
dependencies {
    implementation(files("libs/SadrPosScaleSDK-0.1.0-beta.1.aar"))
    // برای پروژه Java بدون Kotlin runtime:
    implementation("org.jetbrains.kotlin:kotlin-stdlib:2.2.10")
}
```

حداقل API 26. مجوز خواندن و package visibility از Manifest کتابخانه Merge می‌شود. برای فرمان‌ها، در Manifest برنامه مصرف‌کننده مجوز زیر را اضافه کرده و با رضایت کاربر در زمان اجرا درخواست کنید:

```xml
<uses-permission android:name="com.sadr.posscale.permission.CONTROL_SCALE" />
```

مجوز خواندن normal است؛ هر برنامه نصب‌شده‌ای که این مجوز را اعلام کند می‌تواند وزن را بخواند. مجوز کنترل dangerous است و هر درخواست سمت سرویس بررسی می‌شود. این اتصال IPC محلی است، نه مکانیزم احراز هویت شبکه.

## مدل ارتباط و نمونه Kotlin

```kotlin
val client = ScaleClient(this)
client.connect() // فقط درخواست bind
// در main thread و پس از client.isConnected:
client.read { reply ->
    val r = reply.reading
    val grams = r?.takeIf {
        it.isFreshAt(android.os.SystemClock.elapsedRealtime())
    }?.weightGrams
    // null: وزن نامعتبر یا قطع ارتباط؛ 0: وزن واقعی صفر
    val stable = grams != null && r?.stable == true
}
// در onStop:
client.close()
```

خواندن را در UI به‌صورت دوره‌ای (مثلاً هر ۲۵۰ میلی‌ثانیه) و ترجیحاً بدون درخواست قبلی معلق انجام دهید. وزن قدیمی را در زمان مصرف دوباره با isFreshAt بررسی کنید. در قطع سرویس/IPC یا پایان اعتبار ۴۰۰ میلی‌ثانیه‌ای، مقدار قبلی را نامعتبر کنید.

## نمونه Java

```java
import android.os.SystemClock;
import com.sadr.posscale.sdk.ScaleClient;
import com.sadr.posscale.sdk.ScaleReading;

ScaleClient client = new ScaleClient(this);
client.connect();
// پس از isConnected()، در main thread:
client.read(reply -> {
    ScaleReading r = reply.getReading();
    Integer grams = r != null && r.isFreshAt(SystemClock.elapsedRealtime())
        ? r.getWeightGrams() : null;
    // use grams only when non-null
});
// OnStop: client.close();
```

## متدها و مدل داده

| متد | کاربرد |
| --- | --- |
| connect() | درخواست bind غیرهم‌زمان |
| isConnected | وضعیت اتصال IPC |
| read(callback) | دریافت Snapshot |
| zero(callback) | صفر |
| tare(callback) | پارسنگ |
| clearTare(callback) | حذف پارسنگ |
| manualTare(grams, callback) | پارسنگ دستی ۱ تا ۹۹۹۰ گرم |
| close() | آزادسازی IPC بدون توقف سرویس |

ScaleReading شامل serviceActive، model، usbOpen، linkState، status، weightGrams، stable، hardwareStable (nullable)، sampleElapsedRealtimeMs و commandMask است. وزن به صورت گرم صحیح با علامت است؛ وزن نامعتبر null و صفر واقعی 0 است. برای نمایش کیلوگرم مقدار معتبر را بر ۱۰۰۰ تقسیم کنید.

supportsZero، supportsTare، supportsClearTare و supportsManualTare را همراه با معتبر بودن وزن و مجوز کنترل بررسی کنید. POS هر چهار فرمان، T-PLUS/Vista PL صفر و پارسنگ، و Vista B/LSG فقط ارسال وزن دارند. سخت‌افزار و Firmware واقعی باید بررسی شود.

ScaleReply.accepted یعنی فرمان پذیرفته و در صف قرار گرفته، نه ACK فیزیکی یا تکمیل عملیات. error ممکن است NOT_CONNECTED، BUSY، TIMEOUT، DISCONNECTED، INVALID_GRAMS، INVALID_REPLY یا خطای سرویس باشد. هیچ فرمانی را خودکار تکرار نکنید؛ TIMEOUT عدم اجرا را اثبات نمی‌کند. حداکثر ۸ درخواست هم‌زمان، timeout برابر ۱۵۰۰ میلی‌ثانیه. همه فراخوانی‌ها و callbackها در main thread هستند؛ آن را مسدود نکنید.

برنامه اصلی مالک یگانه پورت است. SDK پورت USB، راه‌اندازی سرویس، کالیبراسیون، تنظیمات سریال و موتور داخلی را در اختیار مصرف‌کننده قرار نمی‌دهد.

## HTTP و WebSocket

برای اتصال شبکه، مستند [HTTP API](../api/README.md) را بخوانید. برای اتصال نرم‌افزار اندرویدی روی همان صندوق، SDK پیشنهاد می‌شود. HTTP بدون TLS فقط برای LAN مورد اعتماد است.
