package com.qalam.booxplanner.ui.i18n

import com.qalam.booxplanner.model.AppLanguage
import com.qalam.booxplanner.model.HolidayCategory
import com.qalam.booxplanner.model.MainDestination
import com.qalam.booxplanner.model.PaperTemplate
import com.qalam.booxplanner.model.PenTool
import com.qalam.booxplanner.model.StrokeWidthPreset
import com.qalam.booxplanner.model.WeekStartDay

object QalamStrings {

    fun appName(lang: AppLanguage) = if (lang == AppLanguage.AR) "مفكرة قلم" else "Qalam Planner"
    fun langToggleLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "EN / عربي" else "EN / عربي"
    fun today(lang: AppLanguage) = if (lang == AppLanguage.AR) "اليوم" else "Today"

    fun navLabel(dest: MainDestination, lang: AppLanguage): String = when (dest) {
        MainDestination.DAY -> if (lang == AppLanguage.AR) "اليوم" else "Day"
        MainDestination.WEEK -> if (lang == AppLanguage.AR) "الأسبوع" else "Week"
        MainDestination.MONTH -> if (lang == AppLanguage.AR) "الشهر" else "Month"
        MainDestination.YEAR -> if (lang == AppLanguage.AR) "السنة" else "Year"
        MainDestination.HOLIDAYS -> if (lang == AppLanguage.AR) "المناسبات" else "Holidays"
        MainDestination.AGENDA -> if (lang == AppLanguage.AR) "المواعيد" else "Agenda"
        MainDestination.PEOPLE -> if (lang == AppLanguage.AR) "الأشخاص" else "People"
        MainDestination.SEARCH -> if (lang == AppLanguage.AR) "بحث" else "Search"
        MainDestination.MEETINGS -> if (lang == AppLanguage.AR) "الاجتماعات" else "Meetings"
        MainDestination.SETTINGS -> if (lang == AppLanguage.AR) "الإعدادات" else "Settings"
    }

    fun templateName(template: PaperTemplate, lang: AppLanguage): String = when (template) {
        PaperTemplate.LINED -> if (lang == AppLanguage.AR) "مسطّر" else "Lined"
        PaperTemplate.ARABIC_RULED -> if (lang == AppLanguage.AR) "مسطّر عربي" else "Arabic Ruled"
        PaperTemplate.GRID -> if (lang == AppLanguage.AR) "مربعات" else "Grid"
        PaperTemplate.DOTTED -> if (lang == AppLanguage.AR) "منقّط" else "Dotted"
        PaperTemplate.CORNELL -> if (lang == AppLanguage.AR) "كورنيل للاجتماعات" else "Meeting Cornell"
        PaperTemplate.BLANK -> if (lang == AppLanguage.AR) "فارغ" else "Blank"
    }

    fun toolName(tool: PenTool, lang: AppLanguage): String = when (tool) {
        PenTool.PEN -> if (lang == AppLanguage.AR) "قلم" else "Pen"
        PenTool.QALAM -> if (lang == AppLanguage.AR) "قلم خط" else "Qalam"
        PenTool.HIGHLIGHTER -> if (lang == AppLanguage.AR) "تظليل" else "Highlight"
        PenTool.ERASER -> if (lang == AppLanguage.AR) "ممحاة" else "Eraser"
    }

    fun strokeWidthLabel(preset: StrokeWidthPreset, lang: AppLanguage): String = when (preset) {
        StrokeWidthPreset.EXTRA_FINE -> if (lang == AppLanguage.AR) "دقيق جداً" else "XS"
        StrokeWidthPreset.FINE -> if (lang == AppLanguage.AR) "رفيع" else "S"
        StrokeWidthPreset.MEDIUM -> if (lang == AppLanguage.AR) "متوسط" else "M"
        StrokeWidthPreset.THICK -> if (lang == AppLanguage.AR) "عريض" else "L"
        StrokeWidthPreset.EXTRA_THICK -> if (lang == AppLanguage.AR) "عريض جداً" else "XL"
    }

    fun eraserModeLabel(mode: com.qalam.booxplanner.model.EraserMode, lang: AppLanguage): String = when (mode) {
        com.qalam.booxplanner.model.EraserMode.REGULAR -> if (lang == AppLanguage.AR) "الممحاة العادية (جزئي)" else "Regular Eraser (Partial)"
        com.qalam.booxplanner.model.EraserMode.STROKE -> if (lang == AppLanguage.AR) "ممحاة الخط كامل" else "Stroke Eraser (Whole)"
        com.qalam.booxplanner.model.EraserMode.SELECTION -> if (lang == AppLanguage.AR) "ممحاة التحديد (منطقة)" else "Selection Eraser (Lasso)"
    }

    fun eraserWidthLabel(preset: com.qalam.booxplanner.model.EraserWidthPreset, lang: AppLanguage): String = when (preset) {
        com.qalam.booxplanner.model.EraserWidthPreset.SMALL -> if (lang == AppLanguage.AR) "صغير" else "Small"
        com.qalam.booxplanner.model.EraserWidthPreset.MEDIUM -> if (lang == AppLanguage.AR) "متوسط" else "Medium"
        com.qalam.booxplanner.model.EraserWidthPreset.LARGE -> if (lang == AppLanguage.AR) "كبير" else "Large"
    }

    fun weekStartLabel(day: WeekStartDay, lang: AppLanguage): String = when (day) {
        WeekStartDay.SUNDAY -> if (lang == AppLanguage.AR) "الأحد (الأردن الافتراضي)" else "Sunday (Jordan Default)"
        WeekStartDay.SATURDAY -> if (lang == AppLanguage.AR) "السبت" else "Saturday"
        WeekStartDay.MONDAY -> if (lang == AppLanguage.AR) "الإثنين" else "Monday"
    }

    fun holidayCategoryLabel(cat: HolidayCategory?, lang: AppLanguage): String = when (cat) {
        null -> if (lang == AppLanguage.AR) "الكل" else "All"
        HolidayCategory.NATIONAL -> if (lang == AppLanguage.AR) "وطنية" else "National"
        HolidayCategory.RELIGIOUS -> if (lang == AppLanguage.AR) "دينية" else "Religious"
    }

    // Day Screen & Canvas
    fun paperButtonLabel(template: PaperTemplate, lang: AppLanguage): String {
        val prefix = if (lang == AppLanguage.AR) "الورق" else "Paper"
        return "$prefix: ${templateName(template, lang)}"
    }

    fun stylusOnly(lang: AppLanguage) = if (lang == AppLanguage.AR) "القلم فقط" else "Stylus Only"
    fun fingerRejectedHint(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "وضع القلم فقط مفعّل لمنع لمس راحة اليد — اضغط «القلم فقط» للسماح باللمس بالإصبع"
    else
        "Stylus Only palm rejection is ON — tap \"Stylus Only\" to draw with finger"

    fun undo(lang: AppLanguage) = if (lang == AppLanguage.AR) "تراجع" else "Undo"
    fun redo(lang: AppLanguage) = if (lang == AppLanguage.AR) "إعادة" else "Redo"
    fun clear(lang: AppLanguage) = if (lang == AppLanguage.AR) "مسح" else "Clear"
    fun clearConfirmTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "مسح هذه الصفحة؟ (تأكيد 1 من 2)" else "Clear this page? (Confirm 1 of 2)"
    fun clearConfirmBody(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "هل أنت متأكد من رغبتك في مسح جميع خطوط الكتابة اليدوية في هذه الصفحة؟"
    else
        "Are you sure you want to clear all handwritten strokes on this page?"
    fun clearContinueBtn(lang: AppLanguage) = if (lang == AppLanguage.AR) "نعم، متابعة" else "Yes, Continue"
    fun clearFinalTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "تأكيد نهائي للمسح (2 من 2)" else "Final Confirmation (2 of 2)"
    fun clearFinalBody(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "هل أنت متأكد تماماً؟ سيتم مسح كامل محتوى الكتابة اليدوية في هذه الصفحة الآن."
    else
        "Are you completely sure? All handwriting on this page will be cleared now."
    fun clearFinalBtn(lang: AppLanguage) = if (lang == AppLanguage.AR) "نعم، امسح الصفحة نهائياً" else "Yes, Clear Page"

    fun notesAndScheduleToggle(show: Boolean, lang: AppLanguage) = if (show) {
        if (lang == AppLanguage.AR) "إخفاء الملاحظات" else "Hide Notes"
    } else {
        if (lang == AppLanguage.AR) "📝 ملاحظات" else "📝 Notes"
    }

    fun focusWritingMode(active: Boolean, lang: AppLanguage) = if (active) {
        if (lang == AppLanguage.AR) "إنهاء كامل" else "Exit Wide"
    } else {
        if (lang == AppLanguage.AR) "⛶ كامل" else "⛶ Wide"
    }

    fun pickDateLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "📅 اختر يوماً" else "📅 Pick Date"
    fun prevDayShort(lang: AppLanguage) = if (lang == AppLanguage.AR) "السابق" else "Prev"
    fun nextDayShort(lang: AppLanguage) = if (lang == AppLanguage.AR) "التالي" else "Next"
    fun booxFastInkBadge(lang: AppLanguage) = if (lang == AppLanguage.AR) "⚡ خط BOOX السريع" else "⚡ BOOX Fast Ink"

    // In-App Updater
    fun appUpdateSection(lang: AppLanguage) = if (lang == AppLanguage.AR) "تحديث التطبيق من الداخل" else "In-App Updates"
    fun currentVersionLabel(verName: String, verCode: Int, lang: AppLanguage) =
        if (lang == AppLanguage.AR) "الإصدار الحالي: $verName (بناء $verCode)" else "Current Version: $verName (Build $verCode)"
    fun updateUrlLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "رابط التحديث (JSON أو GitHub Release أو APK مباشر)" else "Update URL (JSON manifest, GitHub release API, or direct .apk)"
    fun checkForUpdateBtn(lang: AppLanguage) = if (lang == AppLanguage.AR) "التحقق من وجود تحديث" else "Check for Update"
    fun downloadAndInstallBtn(lang: AppLanguage) = if (lang == AppLanguage.AR) "تنزيل وتثبيت التحديث" else "Download & Install Update"
    fun installLocalApkBtn(lang: AppLanguage) = if (lang == AppLanguage.AR) "تثبيت تحديث من ملف APK على الجهاز" else "Install Update from Local APK File"
    fun updatePreserveNote(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "التحديث من داخل التطبيق يحافظ على جميع ملاحظاتك وخطوطك واجتماعاتك ومفتاح Gemini دون أي فقدان للبيانات."
    else
        "Updating from inside the app preserves all your handwritten notes, meetings, appointments, and Gemini API key in place."

    fun pageCounter(current: Int, total: Int, lang: AppLanguage) =
        if (lang == AppLanguage.AR) "صفحة $current / $total" else "Page $current / $total"

    fun addPage(lang: AppLanguage) = if (lang == AppLanguage.AR) "+ صفحة" else "+ Page"
    fun deletePage(lang: AppLanguage) = if (lang == AppLanguage.AR) "حذف الصفحة" else "Delete Page"
    fun ocrHandwriting(lang: AppLanguage) = if (lang == AppLanguage.AR) "تحويل لنص (AI)" else "Ink → Text"
    fun tabCanvas(lang: AppLanguage) = if (lang == AppLanguage.AR) "لوحة الكتابة" else "Canvas"
    fun tabNotes(lang: AppLanguage) = if (lang == AppLanguage.AR) "ملاحظات مكتوبة" else "Typed Notes"
    fun tabSchedule(lang: AppLanguage) = if (lang == AppLanguage.AR) "جدول اليوم" else "Schedule"
    fun dailyNotesTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "ملاحظات اليوم النصية" else "Daily Typed Notes"
    fun dailyNotesHint(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "اكتب ملاحظاتك بالعربية أو الإنجليزية هنا، أو استخدم «تحويل الخط لنص» من لوحة الكتابة..."
    else
        "Type mixed Arabic & English notes here, or convert your handwriting with AI OCR..."

    fun extractFromNotes(lang: AppLanguage) = if (lang == AppLanguage.AR) "استخراج المواعيد والمهام (AI)" else "Extract Tasks & Events (AI)"
    fun dayScheduleTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "مواعيد ومهام اليوم" else "Day Appointments & Tasks"
    fun addAppointment(lang: AppLanguage) = if (lang == AppLanguage.AR) "+ موعد / مهمة" else "+ Add Event"
    fun noAppointmentsDay(lang: AppLanguage) = if (lang == AppLanguage.AR) "لا توجد مواعيد أو مهام لهذا اليوم." else "No appointments or tasks for this day."
    fun tapAnyDayHint(lang: AppLanguage) = if (lang == AppLanguage.AR) "اضغط على أي يوم للفتح مباشرة في عرض اليوم" else "Tap any day to open directly in Day view"

    // Holidays & Year
    fun jordanHolidaysTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "المناسبات والأعياد في الأردن" else "Important Jordanian Days"
    fun officialHolidayBadge(lang: AppLanguage) = if (lang == AppLanguage.AR) "عطلة رسمية" else "Official"
    fun weekendLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "عطلة نهاية الأسبوع (جمعة - سبت)" else "Weekend (Fri–Sat)"

    // Appointments & Agenda
    fun filterUpcoming(lang: AppLanguage) = if (lang == AppLanguage.AR) "القادمة" else "Upcoming"
    fun filterToday(lang: AppLanguage) = if (lang == AppLanguage.AR) "اليوم" else "Today"
    fun filterTasks(lang: AppLanguage) = if (lang == AppLanguage.AR) "المهام" else "Tasks"
    fun filterCompleted(lang: AppLanguage) = if (lang == AppLanguage.AR) "المكتملة" else "Completed"
    fun filterAll(lang: AppLanguage) = if (lang == AppLanguage.AR) "الكل" else "All"
    fun syncToCalendar(lang: AppLanguage) = if (lang == AppLanguage.AR) "مزامنة للتقويم" else "Sync Calendar"
    fun syncedBadge(lang: AppLanguage) = if (lang == AppLanguage.AR) "متزامن" else "Synced"
    fun syncAllToCalendar(lang: AppLanguage) = if (lang == AppLanguage.AR) "مزامنة الكل مع تقويم الجهاز" else "Sync All to Device Calendar"
    fun editEvent(lang: AppLanguage) = if (lang == AppLanguage.AR) "تعديل موعد / مهمة" else "Edit Appointment / Task"
    fun newEvent(lang: AppLanguage) = if (lang == AppLanguage.AR) "موعد أو مهمة جديدة" else "New Appointment / Task"
    fun titleLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "العنوان" else "Title"
    fun dateIsoLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "التاريخ (YYYY-MM-DD)" else "Date (YYYY-MM-DD)"
    fun startTimeLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "وقت البدء (HH:mm)" else "Start Time (HH:mm)"
    fun endTimeLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "وقت الانتهاء (HH:mm)" else "End Time (HH:mm)"
    fun locationLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "الموقع" else "Location"
    fun notesLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "ملاحظات" else "Notes"
    fun markAsTask(lang: AppLanguage) = if (lang == AppLanguage.AR) "مهمة (مع مربع إنجاز)" else "Task (with checkbox)"
    fun reminderLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "التذكير قبل الموعد" else "Reminder"
    fun noReminder(lang: AppLanguage) = if (lang == AppLanguage.AR) "بدون" else "None"
    fun atTime(lang: AppLanguage) = if (lang == AppLanguage.AR) "في الوقت" else "At time"
    fun minsBefore(mins: Int, lang: AppLanguage) = if (lang == AppLanguage.AR) "قبل $mins د" else "${mins}m before"
    fun hourBefore(lang: AppLanguage) = if (lang == AppLanguage.AR) "قبل ساعة" else "1h before"
    fun save(lang: AppLanguage) = if (lang == AppLanguage.AR) "حفظ" else "Save"
    fun cancel(lang: AppLanguage) = if (lang == AppLanguage.AR) "إلغاء" else "Cancel"
    fun delete(lang: AppLanguage) = if (lang == AppLanguage.AR) "حذف" else "Delete"
    fun reviewExtractedTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "مراجعة المواعيد والمهام المستخرجة" else "Review Extracted Appointments & Tasks"
    fun saveSelected(lang: AppLanguage) = if (lang == AppLanguage.AR) "حفظ المحدد" else "Save Selected"
    fun alsoSyncCalendar(lang: AppLanguage) = if (lang == AppLanguage.AR) "مزامنة مع تقويم Android / BOOX أيضاً" else "Also sync to Android / BOOX Calendar"

    // Meetings
    fun recordNewMeeting(lang: AppLanguage) = if (lang == AppLanguage.AR) "تسجيل اجتماع جديد (بدون إنترنت)" else "Record New Meeting (Offline AAC)"
    fun startRecording(lang: AppLanguage) = if (lang == AppLanguage.AR) "بدء التسجيل" else "Record"
    fun pauseRecording(lang: AppLanguage) = if (lang == AppLanguage.AR) "إيقاف مؤقت" else "Pause"
    fun resumeRecording(lang: AppLanguage) = if (lang == AppLanguage.AR) "استئناف" else "Resume"
    fun stopAndSave(lang: AppLanguage) = if (lang == AppLanguage.AR) "إيقاف وحفظ" else "Stop & Save"
    fun importAudio(lang: AppLanguage) = if (lang == AppLanguage.AR) "استيراد ملف صوتي" else "Import Audio"
    fun transcribeSummarize(lang: AppLanguage) = if (lang == AppLanguage.AR) "تفريغ وتلخيص بـ Gemini AI" else "Transcribe & Summarize (Gemini)"
    fun renameSpeakers(lang: AppLanguage) = if (lang == AppLanguage.AR) "تسمية المتحدثين" else "Rename Speakers"
    fun copyToDailyNotes(lang: AppLanguage) = if (lang == AppLanguage.AR) "نسخ إلى ملاحظات اليوم" else "Copy to Daily Notes"
    fun reviewMeetingEvents(lang: AppLanguage) = if (lang == AppLanguage.AR) "مراجعة المواعيد المستخرجة" else "Review Extracted Events"
    fun executiveSummary(lang: AppLanguage) = if (lang == AppLanguage.AR) "الملخص التنفيذي" else "Executive Summary"
    fun keyPoints(lang: AppLanguage) = if (lang == AppLanguage.AR) "النقاط الرئيسية" else "Key Points"
    fun decisions(lang: AppLanguage) = if (lang == AppLanguage.AR) "القرارات" else "Decisions"
    fun actionItems(lang: AppLanguage) = if (lang == AppLanguage.AR) "المهام والإجراءات" else "Action Items"
    fun transcriptTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "التفريغ الصوتي حسب المتحدثين" else "Multi-Speaker Transcript"
    fun noMeetingsYet(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "لا توجد اجتماعات مسجلة بعد. سجّل اجتماعاً صوتياً بدون إنترنت أو استورد ملفاً صوتياً."
    else
        "No meetings yet. Record offline AAC audio or import an audio file to get started."

    // Settings
    fun settingsTitle(lang: AppLanguage) = if (lang == AppLanguage.AR) "الإعدادات" else "Settings"
    fun languageSection(lang: AppLanguage) = if (lang == AppLanguage.AR) "اللغة والاتجاه" else "Language & Direction"
    fun hijriOffsetSection(lang: AppLanguage) = if (lang == AppLanguage.AR) "تعديل رؤية الهلال (دائرة الإفتاء الأردنية)" else "Hijri Moon-Sighting Offset (Jordan Iftaa)"
    fun hijriOffsetDesc(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "اضبط التاريخ الهجري بمقدار (-2 إلى +2 يوم) لمطابقة إعلان دائرة الإفتاء العام في الأردن."
    else
        "Adjust Umm al-Qura Hijri dates (-2 to +2 days) to match Jordan's official Iftaa moon sighting."
    fun livePreview(lang: AppLanguage) = if (lang == AppLanguage.AR) "معاينة مباشرة" else "Live Preview"
    fun weekStartSection(lang: AppLanguage) = if (lang == AppLanguage.AR) "بداية الأسبوع" else "Week Start Day"
    fun inkDefaultsSection(lang: AppLanguage) = if (lang == AppLanguage.AR) "إعدادات الكتابة اليدوية (BOOX)" else "Handwriting Defaults (BOOX)"
    fun defaultPaperLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "القالب الافتراضي للصفحات الجديدة" else "Default Paper Template"
    fun geminiSection(lang: AppLanguage) = if (lang == AppLanguage.AR) "ذكاء Gemini الاصطناعي (اختياري)" else "Gemini AI Settings (Optional)"
    fun geminiOfflineNote(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "تعمل المفكرة والتقويم وأعياد الأردن والمواعيد والتسجيل الصوتي بنسبة 100% بدون إنترنت. مفتاح Gemini يُخزّن محلياً على جهازك فقط ويُستخدم عند طلب تحويل الخط لنص أو تفريغ الاجتماعات."
    else
        "Notes, calendar, Jordan holidays, reminders, and audio recording work 100% offline. Your Gemini API key is stored locally on this device only and used when you invoke OCR, diarization, or extraction."
    fun apiKeyLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "مفتاح Gemini API" else "Gemini API Key"
    fun modelLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "نموذج Gemini" else "Gemini Model"
    fun testGeminiBtn(lang: AppLanguage) = if (lang == AppLanguage.AR) "اختبار الاتصال" else "Test Connection"
    fun calendarSyncSection(lang: AppLanguage) = if (lang == AppLanguage.AR) "مزامنة تقويم Android / BOOX" else "Android / BOOX Calendar Sync"
    fun grantCalendarPerm(lang: AppLanguage) = if (lang == AppLanguage.AR) "منح إذن التقويم" else "Grant Calendar Permission"
    fun autoSyncToggle(lang: AppLanguage) = if (lang == AppLanguage.AR) "مزامنة تلقائية عند حفظ موعد جديد" else "Auto-sync new/edited appointments"
    fun targetCalendarLabel(lang: AppLanguage) = if (lang == AppLanguage.AR) "التقويم المستهدف" else "Target Device Calendar"
    fun needApiKeyMsg(lang: AppLanguage) = if (lang == AppLanguage.AR)
        "يرجى إدخال مفتاح Gemini API في الإعدادات أولاً."
    else
        "Please enter your Gemini API key in Settings first."
}
