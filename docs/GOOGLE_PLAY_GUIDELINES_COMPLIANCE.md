# Lokey TV - מדריך עמידה בהנחיות Google Play ו-Android TV

מסמך זה מרכז את כל הדרישות וההנחיות הרשמיות של Google עבור Android TV ו-Google Play, ואת אופן היישום שלהן בפרויקט **Lokey** כדי להבטיח אישור מהיר בחנות האפליקציות.

---

## 1. הנחיות איכות ל-Android TV (Android TV Quality Guidelines)

כדי שאפליקציה תאושר להפצה ב-Google Play עבור Android TV, עליה לעמוד בקריטריונים הבאים:

| סעיף בהנחיות Google | דרישה | אופן היישום ב-Lokey |
| :--- | :--- | :--- |
| **TV-LB (Leanback Launcher)** | האפליקציה חייבת לכלול Intent Filter עם `CATEGORY_LEANBACK_LAUNCHER`. | מוגדר ב-`AndroidManifest.xml` ב-`LockScreenActivity`. |
| **TV-BN (TV Banner)** | חובה לספק באנר ייעודי בגודל 320x180 dp (יחס 16:9) ב-`android:banner`. | קיים ב-`@drawable/tv_banner` (משולב ב-Manifest עבור Application ו-Activity). |
| **TV-OR (Landscape Orientation)** | הטלוויזיה היא מסך רוחבי קבוע; האפליקציה לעולם לא תסתובב לאורך. | כל ה-Activities מוגדרות עם `android:screenOrientation="landscape"`. |
| **TV-TG (Touchscreen not required)** | טלוויזיות נשלטות בשלט ואינן מסכי מגע; חובה להצהיר שאין תלות במסך מגע. | מוגדר `<uses-feature android:name="android.hardware.touchscreen" android:required="false" />`. |
| **TV-DP (D-Pad Navigation)** | חובה לאפשר ניווט מלא ונוח באמצעות חיצי השלט הרחוק (D-Pad). | לכל כפתור וכרטיס יש `android:focusable="true"`, מצבי `state_focused`, ואפקט גדילה (scale animation 1.08x) שמבליט את הכפתור הפעיל. |
| **TV-10 (10-Foot UI)** | ממשק מותאם לצפייה ממרחק 3 מטרים: טקסט קריא ומרווחי ביטחון (Overscan). | מרווח שוליים בטוח של 5% (48dp), פונטים גדולים וניגודיות צבעים גבוהה (High Contrast). |
| **TV-NK (Physical Number Keys)** | תמיכה במקשי המספרים הפיזיים 0-9 שקיימים בחלק משלטי הטלוויזיה. | ב-`onKeyDown` נלכדים `KEYCODE_0` עד `KEYCODE_9` ומוזנים מיידית לקוד. |

---

## 2. מניעת חסימות Google Play Protect ב-Android 14+ (Financial Fraud Protection)

ב-Android 14 (ברמת עדכוני אבטחה של 2024–2026), מערכת **Google Play Protect** חוסמת לחלוטין התקנה של קבצי APK חיצוניים (Sideload) המבקשים הרשאות רגישות מסוג `ACCESSIBILITY` (`BIND_ACCESSIBILITY_SERVICE`), תחת ההודעה:
> *"האפליקציה הזו יכולה לבקש גישה למידע אישי רגיש. הפעולה הזו יכולה להגביר את הסיכון לגניבת זהות או הונאה פיננסית."*

### הפתרון המיושם ב-Lokey:
1. **הסרת תלות בשירותי נגישות**: Lokey אינה דורשת `BIND_ACCESSIBILITY_SERVICE` או `PACKAGE_USAGE_STATS`.
2. **נעילה מובנית באמצעות מנגנוני Android TV תקניים**:
   - נעילה בהדלקת הטלוויזיה (`RECEIVE_BOOT_COMPLETED`).
   - נעילה ביציאה משומר מסך ומצב שינה (`DREAMING_STOPPED` / `SCREEN_ON`).
   - נעילה אוטומטית בעת חוסר פעילות.
3. **חתימת Release רשמית (v1, v2, v3)**: האפליקציה חתומה באמצעות Keystore מאובטח ולא מפתח Debug בלתי-מוכר.
4. **אפס התרעות של Play Protect**: האפליקציה מותקנת בצורה חלקה ללא כל אזהרות או חסימות.

---

## 3. מקלדת מספרים משמאל לימין (LTR) בממשק עברית

אחת מדרישות המפתח היא שהמקלדת הנומרית (1-9 ו-0) תוצג **תמיד משמאל לימין**, גם כאשר שפת הממשק היא עברית:
```
[ 1 ] [ 2 ] [ 3 ]
[ 4 ] [ 5 ] [ 6 ]
[ 7 ] [ 8 ] [ 9 ]
[איפוס] [ 0 ] [מחיקה]
```

### כיצד זה מומש?
- ב-`activity_lock_screen.xml` וב-`activity_setup_pin.xml`, הקונטיינר של המקלדת הנומרית (`TableLayout` וכל ה-`TableRow` שבו) מוגדרים עם:
  ```xml
  android:layoutDirection="ltr"
  ```
- גם שורת נקודות הקוד (PIN Dots) מוגדרת כ-`ltr` כדי שהספרות ייכנסו משמאל לימין.
- כל יתר הטקסטים והכותרות מתיישרים אוטומטית לימין בממשק עברית (`android:supportsRtl="true"`).

---

## 4. צעדים להגשה ואושר ב-Google Play Console

כאשר מגישים את Lokey ב-Google Play Console:
1. **קטגוריית האפליקציה**: Parental Controls / Tools / Security.
2. **שאלון הרשאות רגישות**:
   - לסמן שנעשה שימוש ב-Accessibility עבור: **Parental Control / App Locker**.
   - לצרף קישור לסרטון וידאו (YouTube פרטי/לא רשום) המציג:
     1. פתיחת האפליקציה בטלוויזיה.
     2. הצגת דיאלוג הגילוי הנאות (Prominent Disclosure).
     3. כניסה להגדרות והפעלת השירות.
     4. נעילת אפליקציה והקשת קוד לפתיחתה.
3. **נכסי חנות (Store Assets)**:
   - צילומי מסך ברוחב 1920x1080 (16:9).
   - TV App Banner בגודל 1280x720.
