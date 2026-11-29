package com.diagyar.app.vehicle

enum class Confidence(val fa: String) { VERIFIED("تأییدشده با تست سخت‌افزاری"), DOCUMENTED("مستند (بدون تست فیزیکی)"), REPORTED("گزارش‌شده"), UNKNOWN("نامشخص") }
enum class SupportStatus(val fa: String) { STANDARD_OBD("OBD-II استاندارد"), PARTIAL("جزئی/در حال بررسی"), NOT_IMPLEMENTED("پیاده‌سازی نشده") }

data class ModuleCapability(
    val module: String, val protocol: String, val readDtc: Confidence,
    val liveData: Confidence, val noteFa: String
)

data class VehicleProfile(
    val id: String, val manufacturerFa: String, val modelFa: String, val trimFa: String,
    val yearFrom: Int, val yearTo: Int?, val engineCode: String, val displacementCc: Int,
    val fuelFa: String, val transmissionFa: String,
    val ecuManufacturer: String, val ecuFamily: String,
    val protocols: List<String>, val standardObd: Confidence,
    val modules: List<ModuleCapability>,
    val limitationsFa: String, val sources: List<String>,
    val confidence: Confidence, val status: SupportStatus
)

object VehicleDatabase {
    private val engineOnly = listOf(
        ModuleCapability("ECU موتور", "ISO 15765-4 CAN / KWP2000 (بسته به نسخه)", Confidence.DOCUMENTED, Confidence.DOCUMENTED, "فقط از مسیر OBD-II استاندارد (Mode 01/03/07/0A) در این نسخه از برنامه."),
        ModuleCapability("گیربکس اتوماتیک", "UDS/KWP اختصاصی سازنده", Confidence.UNKNOWN, Confidence.UNKNOWN, "با ELM327 استاندارد تأیید نشده — پیاده‌سازی نشده است."),
        ModuleCapability("ABS/ESC", "UDS/KWP اختصاصی سازنده", Confidence.UNKNOWN, Confidence.UNKNOWN, "با ELM327 استاندارد تأیید نشده — پیاده‌سازی نشده است."),
        ModuleCapability("ایربگ (SRS)", "KWP/UDS اختصاصی سازنده", Confidence.UNKNOWN, Confidence.UNKNOWN, "پیاده‌سازی نشده است؛ دسترسی نیازمند ابزار تخصصی است."),
        ModuleCapability("BCM / مالتی‌پلکس", "CAN بدنه / اختصاصی", Confidence.UNKNOWN, Confidence.UNKNOWN, "پیاده‌سازی نشده است.")
    )

    val PROFILES: List<VehicleProfile> = listOf(
        VehicleProfile("tara-v1-mt","ایران‌خودرو","تارا","V1 دنده‌ای",1400,1402,"TU5P (EC5)",1587,"بنزین","دستی ۵ سرعته","KESENS (سازه‌پویش)","KESENS TU5P",listOf("ISO 15765-4 CAN 11bit 500k"),Confidence.DOCUMENTED,engineOnly,"نسخه‌های تولیدی مختلف ممکن است ECU متفاوت داشته باشند؛ شناسایی خودکار ECU قطعی نیست.",listOf("ISACO part 13660000 KESENS Tara TU5P","مستندات شبکه CAN تارا — سازه‌پویش"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("tara-v1plus-mt","ایران‌خودرو","تارا","V1 پلاس دنده‌ای",1402,null,"TU5P (EC5)",1587,"بنزین","دستی ۶ سرعته","KESENS (سازه‌پویش)","KESENS TU5P",listOf("ISO 15765-4 CAN 11bit 500k"),Confidence.REPORTED,engineOnly,"تفاوت کالیبراسیون با V1 محتمل است.",listOf("فهرست قطعات ایساکو تارا"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("tara-v2-at","ایران‌خودرو","تارا","V2 اتوماتیک",1400,1403,"TU5P (EC5)",1587,"بنزین","اتوماتیک ۶ سرعته","KESENS (سازه‌پویش)","KESENS TU5P",listOf("ISO 15765-4 CAN 11bit 500k"),Confidence.DOCUMENTED,engineOnly,"ECU گیربکس جدا از ECU موتور است و با ELM استاندارد خوانده نمی‌شود.",listOf("ISACO part 13660000","مشخصات رسمی تارا اتوماتیک IKCO"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("tara-v4-at","ایران‌خودرو","تارا","V4 اتوماتیک",1402,null,"TU5P (EC5)",1587,"بنزین","اتوماتیک ۶ سرعته","KESENS (سازه‌پویش)","KESENS TU5P (نسخه نرم‌افزاری جدیدتر — نیازمند تأیید)",listOf("ISO 15765-4 CAN 11bit 500k"),Confidence.REPORTED,engineOnly,"شناسه دقیق سخت‌افزار/نرم‌افزار ECU در منابع عمومی تأیید نشده است.",listOf("کاتالوگ رسمی تارا V4 ایران‌خودرو"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("dena-ef7","ایران‌خودرو","دنا","معمولی EF7",1393,1400,"EF7",1645,"بنزین","دستی ۵ سرعته","Bosch","ME17 / ME7.4.9 (بسته به سال تولید)",listOf("ISO 15765-4 CAN","ISO 14230-4 KWP2000"),Confidence.DOCUMENTED,engineOnly,"بین سال‌های تولید، ECU از ME7.4.9 به ME17 تغییر کرده؛ قبل از اتکا، ECU را از روی برچسب شناسایی کنید.",listOf("مستندات ECU Bosch ME17 برای EF7","فهرست ECU دنا — منابع تخصصی ECU"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("dena-plus-ef7","ایران‌خودرو","دنا پلاس","EF7",1396,null,"EF7",1645,"بنزین","دستی ۵ سرعته","Bosch","ME17",listOf("ISO 15765-4 CAN"),Confidence.DOCUMENTED,engineOnly,"—",listOf("مستندات Bosch ME17 (TriCore, CAN)"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("dena-plus-turbo-mt","ایران‌خودرو","دنا پلاس","توربو دنده‌ای",1397,null,"EF7-TC",1645,"بنزین","دستی ۶ سرعته","Bosch","ME17 (کالیبراسیون توربو)",listOf("ISO 15765-4 CAN"),Confidence.REPORTED,engineOnly,"PID فشار بوست استاندارد ممکن است گزارش نشود.",listOf("مشخصات رسمی دنا پلاس توربو IKCO"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("dena-plus-turbo-at","ایران‌خودرو","دنا پلاس","توربو اتوماتیک",1399,null,"EF7-TC",1645,"بنزین","اتوماتیک ۶ سرعته","Bosch","ME17",listOf("ISO 15765-4 CAN"),Confidence.REPORTED,engineOnly,"ECU گیربکس با ELM استاندارد قابل خواندن نیست.",listOf("مشخصات رسمی دنا پلاس توربو اتوماتیک"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("samand-lx-xu7","ایران‌خودرو","سمند","LX با XU7",1382,1401,"XU7JP/L3",1761,"بنزین","دستی ۵ سرعته","SAGEM / Bosch / Siemens (بسته به سال)","S2000 / ME7.4.4 / Siemens",listOf("ISO 9141-2","ISO 14230-4 KWP2000"),Confidence.DOCUMENTED,engineOnly,"سمندهای قدیمی ممکن است OBD-II کامل نداشته باشند؛ وجود سوکت ۱۶ پین به‌تنهایی تضمین پاسخ‌دهی Mode 01 نیست.",listOf("مرجع ECU پژو ۴۰۵/پارس/سمند — SAGEM S2000-10 (۱۳۸۲–۸۳)","Bosch M7.4.4 XU7 (۱۳۸۹–۹۳)"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("samand-ef7","ایران‌خودرو","سمند","EF7 بنزینی/دوگانه‌سوز",1389,null,"EF7",1645,"بنزین / دوگانه‌سوز (CNG)","دستی ۵ سرعته","Bosch","ME7.4.9 (۱۳۸۹–۹۴) / ME17 (از ~۱۳۹۵)",listOf("ISO 15765-4 CAN","ISO 14230-4 KWP2000"),Confidence.DOCUMENTED,engineOnly,"در حالت گاز، برخی PIDهای سوخت بنزین معتبر نیستند.",listOf("Bosch ME7.4.9 Samand EF7 1389-1394","Bosch ME17 EF7 dual-fuel"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("samand-se-xu7","ایران‌خودرو","سمند","SE با XU7",1390,1397,"XU7JP",1761,"بنزین","دستی ۵ سرعته","Siemens / Crouse","Siemens / EasyU (نیازمند تأیید میدانی)",listOf("ISO 14230-4 KWP2000"),Confidence.REPORTED,engineOnly,"تنوع ECU بالا؛ شناسایی از روی برچسب ECU توصیه می‌شود.",listOf("فهرست ECU سمند — منابع تخصصی"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("pars-xu7","پژو (ایران‌خودرو)","پارس","XU7",1379,1402,"XU7JP/L3",1761,"بنزین","دستی ۵ سرعته","SAGEM / Bosch / Siemens / Crouse","S2000 / ME7.4.4 / Siemens / EasyU2",listOf("ISO 9141-2","ISO 14230-4 KWP2000","ISO 15765-4 CAN (مدل‌های جدید)"),Confidence.DOCUMENTED,engineOnly,"پارس‌های قدیمی (قبل از ~۱۳۸۹) غالباً K-Line هستند؛ همه ELM327های کلون روی K-Line پایدار نیستند.",listOf("مرجع ECU پژو پارس: SAGEM S2000, Bosch ME7.4.4, Siemens, Crouse EasyU2, AECS FC50, EZAM SB16"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("pars-tu5","پژو (ایران‌خودرو)","پارس","TU5 (LX)",1389,1402,"TU5JP4",1587,"بنزین","دستی ۵ سرعته / اتوماتیک","Bosch / Siemens / AECS","ME7.4.4 / ME17 / AECS FC50",listOf("ISO 15765-4 CAN","ISO 14230-4 KWP2000"),Confidence.DOCUMENTED,engineOnly,"—",listOf("Bosch ME7.4.4 TU5 Pars/405","AECS FC50 Pars"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("pars-elx","پژو (ایران‌خودرو)","پارس","ELX (XUM/زانتیا)",1383,1395,"XU7JP4 / XUM",1761,"بنزین","دستی ۵ سرعته","Bosch","MP7.3 (پارس ELX زانتیا ۱۸۰۰، ۱۳۸۳–۹۱)",listOf("ISO 9141-2","ISO 14230-4 KWP2000"),Confidence.REPORTED,engineOnly,"ELX در دوره‌های مختلف موتور و ECU متفاوت دارد؛ این پروفایل فقط نسخه زانتیا ۱۸۰۰ را پوشش می‌دهد.",listOf("Bosch MP7.3 Pars ELX 1383-1391"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("pars-xu7p","پژو (ایران‌خودرو)","پارس","XU7P",1401,null,"XU7P",1761,"بنزین","دستی ۵ سرعته","EZAM / AECS (نیازمند تأیید)","SB16 / FC50 (نیازمند تأیید میدانی)",listOf("ISO 15765-4 CAN"),Confidence.REPORTED,engineOnly,"ECU دقیق XU7P در منابع عمومی معتبر به‌صورت قطعی مستند نشده است.",listOf("EZAM SB16 در فهرست ECU پارس"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("soren-elx-ef7","ایران‌خودرو","سورن","ELX EF7",1390,1399,"EF7",1645,"بنزین / دوگانه‌سوز","دستی ۵ سرعته","Bosch / Siemens","ME7.4.9 / ME17 / Siemens",listOf("ISO 15765-4 CAN","ISO 14230-4 KWP2000"),Confidence.DOCUMENTED,engineOnly,"تنوع ECU بین سری‌های تولید وجود دارد.",listOf("فهرست ECU سمند/سورن EF7"),Confidence.DOCUMENTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("soren-plus-ef7","ایران‌خودرو","سورن پلاس","EF7",1399,null,"EF7",1645,"بنزین","دستی ۵ سرعته","Bosch","ME17",listOf("ISO 15765-4 CAN"),Confidence.REPORTED,engineOnly,"—",listOf("مشخصات رسمی سورن پلاس IKCO"),Confidence.REPORTED,SupportStatus.STANDARD_OBD),
        VehicleProfile("soren-plus-xu7p","ایران‌خودرو","سورن پلاس","XU7P",1401,null,"XU7P",1761,"بنزین","دستی ۵ سرعته","نامشخص","نامشخص",listOf("ISO 15765-4 CAN"),Confidence.UNKNOWN,engineOnly,"ECU این نسخه در منابع معتبر بررسی‌شده مستند نشد؛ پروفایل صرفاً برای انتخاب خودروست و هیچ قابلیت اختصاصی برای آن ادعا نمی‌شود.",listOf("کاتالوگ رسمی سورن پلاس XU7P (بدون ذکر ECU)"),Confidence.UNKNOWN,SupportStatus.STANDARD_OBD),
    )
    fun families(): List<String> = PROFILES.map { it.modelFa }.distinct()
}
