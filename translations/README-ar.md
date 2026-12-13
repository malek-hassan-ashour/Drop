<div dir="rtl" align="center">

<img src="../assets/drop-icon.png" width="136" height="136" alt="أيقونة DROP Downloader الرسمية" />

# DROP Downloader

**تطبيق حديث وسريع لتنزيل الفيديو والصوتيات على أندرويد**

[![Version](https://img.shields.io/badge/Version-v1.1.1-BDF51B?style=flat&labelColor=151813)](../CHANGELOG.md)
[![GitHub Release](https://img.shields.io/github/v/release/malekhassan384-ship-it/Drop-Downloader-?color=151813&label=Latest%20Release&logo=github)](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest)
[![Android CI](https://github.com/malekhassan384-ship-it/Drop-Downloader-/actions/workflows/android.yml/badge.svg)](https://github.com/malekhassan384-ship-it/Drop-Downloader-/actions/workflows/android.yml)
[![Platform](https://img.shields.io/badge/Android-7.0%20--%2016%20(API%2024--36)-3A7304?style=flat&logo=android&logoColor=white)](#التوافق)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-151813?style=flat)](../LICENSE)
[![Telegram](https://img.shields.io/badge/Telegram-@Sphin__88-26A5E4?style=flat&logo=telegram&logoColor=white)](https://t.me/Sphin_88)

[English](../README.md) &nbsp;|&nbsp; [العربية](README-ar.md) &nbsp;|&nbsp; [الموقع الرسمي](https://drop-website-one.vercel.app/) &nbsp;|&nbsp; [الإصدارات](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases)

</div>

---

## نظرة عامة

**DROP Downloader** (`com.malek.dropdownloader`) هو تطبيق أندرويد مفتوح المصدر مطوّر بلغة Kotlin وJetpack Compose من تطوير **Malek Hassan Ashour**. يجمع التطبيق بين محركات **yt-dlp** و**FFmpeg** و**aria2c**، ومشغّل وسائط داخلي عبر **AndroidX Media3**، ونظام **جدولة التنزيلات في الخلفية** محليًا، ونظام تحديثات يتحقق من إصدارات GitHub الرسمية باستخدام بصمة **SHA-256** وتوقيع الحزمة.

## التنزيل والإصدارات

| القناة | الرابط | ملاحظات |
| --- | --- | --- |
| **الموقع الرسمي** | [drop-website-one.vercel.app](https://drop-website-one.vercel.app/) | البوابة الرسمية للتطبيق |
| **أحدث إصدار على GitHub** | [Latest Release](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest) | ملف APK موقّع + بصمة `.sha256` عند نشر الوسم |
| **جميع الإصدارات** | [GitHub Releases](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases) | سجل الإصدارات وملاحظات التحديث |
| **معرّف الحزمة والإصدار** | `com.malek.dropdownloader` | الإصدار الحالي في الكود: **`v1.1.1`** (`versionCode: 200000160`) |

## المميزات الرئيسية

- **تنزيل متعدد المنصات**: دعم تنزيل الفيديو والصوت من المواقع المدعومة عبر [yt-dlp](https://github.com/yt-dlp/yt-dlp) (`youtubedl-android` `0.17.3`).
- **جدولة التنزيلات في الخلفية**: تحديد تاريخ ووقت للتنزيل وتشغيله محليًا عبر `WorkManager` و`AlarmManager` مع حالات واضحة (`Scheduled`, `Waiting for Internet`, `Downloading`, `Completed`, `Failed`, `Cancelled`).
- **مشغّل وسائط داخلي (Media3)**:
  - **مشغّل الفيديو**: وضع ملء الشاشة، إيماءات السطوع ومستوى الصوت والتقديم/التأخير، سرعة التشغيل، قفل عناصر التحكم، استكمال المشاهدة، ودعم نافذة داخل نافذة (PiP).
  - **مشغّل الصوت**: تشغيل بالخلفية عبر `AudioPlaybackService` (`MediaSessionService`) مع شريط مصغّر وإشعارات التحكم بالوسائط.
- **تحويل الصوت والبيانات الوصفية**: استخراج الصوت (`MP3`, `M4A`, `Opus`, `FLAC`) وتضمين الصور المصغّرة والترجمات والفصول وSponsorBlock، مع دعم قوالب الأوامر المخصصة.
- **تحديث يومي لمحرك التنزيل**: تحديث تلقائي يومي في الخلفية لمحرك `yt-dlp` عبر `EngineDailyUpdateWorker` مع إمكانية التحديث اليدوي من الإعدادات.
- **تحقق آمن من تحديثات التطبيق**: فحص [إصدارات GitHub الرسمية](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases) داخل التطبيق مع التحقق من SHA-256 وتوقيع الحزمة قبل التثبيت.

## التوافق

- **أقل إصدار أندرويد مدعوم**: Android 7.0 (`API 24`)
- **الإصدار المستهدف**: Android 16 (`API 36`)
- **المعمارية الافتراضية**: `arm64-v8a` (مع دعم البناء الشامل عبر GitHub Actions)

## الأدلة والوثائق (English)

- [دليل التثبيت والتحقق (Installation Guide)](../docs/INSTALLATION.md)
- [تفاصيل محرك التنزيل (Download Engine)](../docs/ENGINE.md)
- [الأسئلة الشائعة (FAQ)](../docs/FAQ.md)
- [دليل الإصدارات (Releases Guide)](../docs/RELEASES.md)
- [سجل التغييرات (Changelog)](../CHANGELOG.md)

## الروابط الرسمية والدعم

- **المطور**: Malek Hassan Ashour — [GitHub](https://github.com/malekhassan384-ship-it)
- **المستودع الرسمي**: [Drop-Downloader-](https://github.com/malekhassan384-ship-it/Drop-Downloader-)
- **الموقع الرسمي**: [drop-website-one.vercel.app](https://drop-website-one.vercel.app/)
- **قناة Telegram**: [t.me/Sphin_88](https://t.me/Sphin_88)
- **البريد الإلكتروني للدعم الفني**: [malekhassan384@gmail.com](mailto:malekhassan384@gmail.com)

## الترخيص والإشعارات القانونية

يتوفر التطبيق بموجب رخصة **GNU General Public License v3.0 (GPL-3.0)**. راجع ملف [LICENSE](../LICENSE) وملف [THIRD_PARTY_NOTICES.md](../THIRD_PARTY_NOTICES.md) للاطلاع على حقوق المكونات مفتوحة المصدر.
