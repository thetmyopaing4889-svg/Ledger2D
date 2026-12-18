# Cherry 2D ကို အသုံးပြုတဲ့ လမ်းကြောင်းနဲ့ အလုပ်လုပ်ပုံ

၂၀၂၆ ဒီဇင်ဘာ ၁၈ ရက် · [စစ်ထားတဲ့ source](https://github.com/thetmyopaing4889-svg/Ledger2D/tree/ce834cb96e7e06a77804be03ead993f1056ecefe) · [မေးခွန်း ၃၂ ခုရဲ့ ရလဒ်](CHERRY_RETRIEVAL_CHECK_26.md) · [စကားဆက်မေးခွန်းနဲ့ အချက်အလက် တိုက်စစ်ချက်](CHERRY_WORKFLOW_EVIDENCE_26.md) · [လုပ်ငန်းမှတ်တမ်း](CHERRY_AI_PROGRESS.md)

ဒီမှတ်တမ်းက Preview 26 အထိ မျက်နှာပြင်၊ စည်းမျဉ်းနဲ့ ဒေတာသိမ်းပုံတွေကို code ကနေ လိုက်ဖတ်ထားတဲ့ ဒုတိယအကြိမ် လေ့လာချက်ပါ။ အခန်းတိုင်းက လက်တွေ့မေးခွန်းဟာ နမူနာဖြစ်ပြီး အောက်က စမ်းသပ်မှုက ဆက်စပ်စည်းမျဉ်းကိုသာ စစ်ထားတာပါ။ ဒီလမ်းညွှန်ကို ရေးပြီးတာနဲ့ ဖုန်းထဲက Cherry က အလိုအလျောက် ဖတ်နိုင်မှာ မဟုတ်ပါ။ အပိုင်း ၆ မှာ ပိုင်ရှင်ကိုယ်တိုင် ရှင်းပြထားတဲ့ သုံးစွဲပုံ ပါတယ်။ ကျန်လမ်းကြောင်းတွေကို ဖုန်းပေါ်မှာ လက်တွေ့အတည်ပြုဖို့ ကျန်တယ်။ အောက်မှာ ရည်ညွှန်းထားတဲ့ စမ်းသပ်မှုအမည်တွေကို Preview 26 ရဲ့ ရလဒ်ဖိုင်တွေနဲ့ တိုက်စစ်ထားတယ်။ စမ်းသပ်မှုတစ်ခုချင်းက စာမျက်နှာတစ်ခုလုံးကို လွှမ်းခြုံတယ်လို့ မယူရ။

**Cherry ဖြေတဲ့အခါ** သုံးနည်းမေးရင် လက်ရှိမြင်ရတဲ့ နေရာနဲ့ နှိပ်ရမယ့် ခလုတ်ကို ပြောပါ။ စာရင်းထဲက အမှန်တကယ်ပမာဏ မေးရင် ရက်၊ အကြိမ်နဲ့ သက်ဆိုင်သူကို စစ်ပြီးမှ ဖုန်းက ပြန်ပေးတဲ့အဖြေကို သုံးပါ။ အတည်ပြုချက် လိုအပ်တဲ့ အလုပ်ဆိုရင် မူကြမ်းနဲ့ သိမ်းပြီးသားကို ခွဲပြပါ။

| စိတ်ဝင်စားတဲ့အပိုင်း | အခန်း |
| --- | --- |
| App စဖွင့်ခြင်း၊ ရက်နဲ့လူရွေးခြင်း | 01–04 |
| စာရင်းသွင်းခြင်း၊ ကန့်သတ်ချက်၊ ငွေစာရင်း | 05–09 |
| LIVE၊ ရလဒ်ဟောင်း၊ Analysis နဲ့ Better Data | 10–15 |
| Backup နဲ့ Cherry AI | 16–20 |

## 01 · App ကို စဖွင့်ချိန်

App ကို ဖွင့်ရင် မိတ်ဆက်အဆင့် ပြီးမပြီးပေါ်မူတည်ပြီး Welcome သို့မဟုတ် Home ကို ရောက်တယ်။ စတင်ချိန်မှာ မပြီးဆုံးခဲ့တဲ့ အရန်ဖိုင်ပြန်ထည့်မှုရှိရင် ပင်မစနစ်က UI နဲ့ LIVE မစခင် ပြန်စစ်တယ်။

**ခွဲခြားရမည့်အချက်** — ဖုန်းပြန်ဖွင့်ချိန် အရင်က ရွေးခဲ့တဲ့ပွဲ၊ အရန်ဖိုင် ပြန်ထည့်ပြီးမပြီးနဲ့ လက်ရှိ App မျိုးကွဲကို ခွဲစစ်ပါ။ Preview နဲ့ မူလ App ရဲ့ ဒေတာကို တူတယ်လို့ မယူဆပါနဲ့။

**Restore လုပ်ရင်း App ပိတ်သွားရင် အရင်မူကြမ်း ကျန်မလား။**

ပြန်ဖွင့်ချိန်မှာ LIVE စတင်မလုပ်ခင် Restore ရဲ့ နောက်ဆုံးအဆင့်ကို စစ်တယ်။ ပြန်ထည့်တာ မပြီးခဲ့ရင် အရင်ဒေတာနဲ့ မူကြမ်းကို ထိန်းထားတယ်။ ပြီးကြောင်း မှတ်သားပြီးသားဆိုရင် ပြန်ထည့်ထားတဲ့ဒေတာကို ဆက်သုံးပြီး မူကြမ်းဟောင်းကို ရှင်းတယ်။ Welcome ပေါ်လာတာတစ်ခုတည်းနဲ့ Restore အောင်မြင်မအောင်မြင် မဆုံးဖြတ်နိုင်ဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LedgerApplication.kt L40–84](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/LedgerApplication.kt#L40-L84) · [CherryBackupManager.kt L49–81](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupManager.kt#L49-L81) · [LedgerNav.kt L27–65](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt#L27-L65)

Preview 26 · `CherryFullProfileRestoreTest.pendingRestoreRecoveryRetainsOriginalDraftButCommittedRecoveryOnlyCleansDraft` ✓

အခြားဆက်စပ်ဖိုင်များ


[LedgerApplication.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/LedgerApplication.kt) · [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) · [build.gradle.kts](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/build.gradle.kts) · [cherry-ai-lite-app.yml](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/.github/workflows/cherry-ai-lite-app.yml)

`StableReleaseImportContractTest` (3) · `WorkingContextStoreTest` (8)

</details>

## 02 · သွင်းထားတဲ့စာရင်းကို ပြန်ရှာခြင်း

Home → ထိုးသား → သွင်းထားသောစာရင်း။ ဒိုင်၊ ထိုးသား၊ ရက်နဲ့ အကြိမ် ရွေးထားတာကို စစ်ပါ။ စာရင်းတစ်စောင်မှာ မူလစာနဲ့ သိမ်းချိန်က နှုန်းတွေရှိပြီး ဂဏန်းလိုင်းတွေက အဲဒီစာရင်းနဲ့ ချိတ်ထားတယ်။

**ခွဲခြားရမည့်အချက်** — လက်ရှိ ဒိုင်ပြောင်းထားရင် အရင်စာရင်းကို မူလသိမ်းထားတဲ့ ဒိုင်အောက်မှာ စစ်ပါ။ နာမည်တူသူတွေကို ID ခွဲခြားပြီးမှ စာရင်းဖတ်ပါ။

**Home မှာ လွန်ခဲ့တဲ့အပတ်ကို ပွတ်ကြည့်ပြီး စာရင်းသွင်းရင် အဲဒီအပတ်ထဲ ဝင်မလား။**

အပတ်ပြက္ခဒိန်ရဲ့ မြှားနဲ့ ပွတ်ရွှေ့တာက ပြထားတဲ့အပတ်ကိုပဲ ပြောင်းတယ်။ ပွဲကိုနှိပ်ရင် အကျဉ်းချုပ်ကြည့်နိုင်တယ်။ စာရင်းသွင်းမယ့် ရက်နဲ့အကြိမ်ကို စာရင်းသွင်းတဲ့ မျက်နှာပြင်မှာ ထပ်စစ်ပါ။ ထိုးသား ဒိုင်ပြောင်းထားရင်လည်း စာရင်းဟောင်းကို အဲဒီတုန်းက သိမ်းခဲ့တဲ့ ဒိုင်အောက်မှာ ရှာပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Screens.kt L535–586](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L535-L586) · [WorkingContext.kt L10–32](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/design/WorkingContext.kt#L10-L32) · [Daos.kt L62–94](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt#L62-L94)

Preview 26 · `RoomAgentStatementTest.transferredCustomerKeepsHistoricalBetUnderTheAgentSavedOnTheEntry` ✓

အခြားဆက်စပ်ဖိုင်များ


[LedgerDatabase.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/database/LedgerDatabase.kt) · [Entities.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/database/Entities.kt) · [Daos.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt) · [CherryScopedLedgerRead.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryScopedLedgerRead.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`RoomDrawLedgerTest` (5) · `CherryNativeReadTest` (11)

</details>

## 03 · မူလရက်နဲ့ အကြိမ် ရွေးပုံ

Home မှာ မြင်ရတဲ့ ယနေ့ရက်နဲ့ အလုပ်လုပ်နေတဲ့ ရက်ကို အရင်ခွဲပါ။ ပုံမှန်အလုပ်လုပ်ရက်မှာ အသစ်စဖွင့်ရင် ဖုန်းရဲ့ ဒေသစံတော်ချိန် 12:01 မတိုင်မီ မနက်၊ 16:30 မတိုင်မီ ညနေ၊ ထို့နောက် နောက်အလုပ်လုပ်ရက် မနက်ကို ရွေးတယ်။ ပိတ်ရက်နဲ့ စနေ၊ တနင်္ဂနွေကို ကျော်တယ်။

**ခွဲခြားရမည့်အချက်** — ဒီနေ့မနက်အတွက် ပုံမှန်စာရင်းသွင်းချိန်က 12:00 မှာ ပိတ်တယ်။ 12:00–12:01 အတွင်း မနက်ပွဲ ပြနေသေးတာက အသစ်သွင်းခွင့် ရှိတယ်လို့ မဆိုလိုဘူး။ ကိုယ်တိုင်ရွေးထားတဲ့ပွဲနဲ့ အသစ်စဖွင့်ချိန်တန်ဖိုးကိုလည်း ခွဲပါ။

**နေ့လယ် ၁၂ နာရီတိတိမှာ မနက်ပွဲပဲ ပြနေပေမဲ့ ဘာလို့ သွင်းလို့မရတာလဲ။**

ဖွင့်ရက်မှာ App ကို အသစ်စဖွင့်ရင် ဖုန်းအချိန် ၁၁:၅၉ မှာ မနက်ပွဲဖွင့်နေတယ်။ ၁၂:၀၀ မှာ မနက်ပွဲကို ရွေးထားဆဲ ဖြစ်ပေမဲ့ ပုံမှန်လက်ခံချိန် ကုန်ပြီ။ ၁၂:၀၁ မှာ ညနေပွဲ၊ ၁၆:၃၀ မှာ နောက်ဖွင့်ရက် မနက်ပွဲ ဖြစ်တယ်။ စဖွင့်ပြီးနောက် အချိန်ပြောင်းတိုင်း၊ ပိတ်ရက်ထည့်တိုင်း ကိုယ်တိုင်ရွေးထားတာကို အလိုအလျောက် အစားမထိုးဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[DrawSchedule.kt L14–49](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawSchedule.kt#L14-L49) · [WorkingContext.kt L10–32](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/design/WorkingContext.kt#L10-L32) · [LedgerNav.kt L27–52](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt#L27-L52)

Preview 26 · `WorkingContextStoreTest.adding_a_closed_day_does_not_change_an_existing_manual_context` ✓

အခြားဆက်စပ်ဖိုင်များ


[DrawSchedule.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawSchedule.kt) · [WorkingContext.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/design/WorkingContext.kt) · [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) · [QuickEntryBubble.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/QuickEntryBubble.kt) · [LiveSchedulePolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/LiveSchedulePolicy.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) · [DirectEntryBatchWriter.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt)

`DrawScheduleTest` (10) · `WorkingContextStoreTest` (8)

</details>

## 04 · ဒိုင်၊ ထိုးသားနဲ့ နှုန်းထား

Home မှာ ဒိုင်အသစ် သို့မဟုတ် ထိုးသားအသစ်ကို ရွေးနိုင်တယ်။ ထိုးသားအသစ်အတွက် ဆိုင်ရာဒိုင်ကို အရင်ရွေးတယ်။ ရှိပြီးသားအချက်အလက်ကို သက်ဆိုင်ရာစာရင်းကနေ ပြန်ဖွင့်နိုင်တယ်။

**ခွဲခြားရမည့်အချက်** — ဒိုင်နှုန်းကို ဘယ်ရက်၊ ဘယ်အကြိမ်က စသုံးမလဲ စစ်ပါ။ ပွဲတစ်ပွဲကိုသာ ပြင်တာနဲ့ နောက်ပွဲတွေအတွက်ပါ ပြောင်းတာ ကွာတယ်။ ထိုးသားကော်မရှင်ကို ပွဲသီးသန့်နှုန်း၊ အဲဒီပွဲအထိ သက်ရောက်နေတဲ့နှုန်း၊ မူလနှုန်း အစဉ်လိုက် ရှာတယ်။

**ထိုးသားအမည်ပြင်ပြီးရင် အရင်ကော်မရှင်နှုန်းပါ ပြောင်းသွားမလား။**

အသစ်ဖွင့်ချိန်မှာ ကနဦးနှုန်းကို သုံးတယ်။ ရှိပြီးသား ပရိုဖိုင်ကို ပြင်သိမ်းရင် အရင်နှုန်းကို ထိန်းထားတယ်။ နှုန်းသီးသန့်ပြင်တဲ့အခါ ရွေးထားတဲ့ပွဲတစ်ကြိမ်အတွက် ပြင်တာနဲ့ နောက်ပွဲတွေအထိ သက်ရောက်တာကို ခွဲစစ်ပါ။ ဥပမာ ပုံမှန်ဖွင့်ရက် ၁၆:၃၀ မှာ စာရင်းသွင်းဖို့ မူလရွေးချယ်မှုက နောက်ဖွင့်ရက်ကို ရောက်ပေမဲ့ နှုန်းပြင်ဖို့ သတ်မှတ်တဲ့ လက်ရှိပွဲက ဒီနေ့ညနေ ဖြစ်နေသေးတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LedgerViewModel.kt L226–268](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt#L226-L268) · [Repositories.kt L62–92](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt#L62-L92) · [DrawRatePolicy.kt L13–26](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawRatePolicy.kt#L13-L26)

Preview 26 · `RoomSessionRepricingTest.commissionChangeRepricesTheSelectedCustomersWholeSessionOnly` ✓

အခြားဆက်စပ်ဖိုင်များ


[LedgerViewModel.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt) · [ProfilePhotoTransaction.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/profile/ProfilePhotoTransaction.kt) · [Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) · [CherryProfileConfirmation.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryProfileConfirmation.kt)

`AtomicProfileSaveTest` (3) · `RoomSessionRepricingTest` (2)

</details>

## 05 · အမြန်စာရင်းသွင်းခြင်း

မူလ release ရဲ့ Direct Quick Entry မှာ Home အောက်ဘက် အလယ်ခလုတ် → ဒိုင်၊ ထိုးသား၊ ရက်၊ အကြိမ် → Input Box မှာ စာရေး → အကြိုစစ် → အတည်ပြု။ မျက်နှာပြင်က “အထူး” ကို code မှာ MANUAL လို့ သုံးထားတယ်။

**ခွဲခြားရမည့်အချက်** — စာတစ်စောင်ချင်း ခွဲဖတ်ပြီး အစုလိုက် ကန့်သတ်ချက်စစ်တယ်။ အမှားပါတဲ့စာကို အရင်ပြင်ရတယ်။ သိမ်းချိန်မှာ ထပ်စစ်ပြီး အတည်ပြုမှတ်တမ်းနဲ့ စာရင်းကို အတူသိမ်းတယ်။ တူတဲ့စာနှစ်စောင်နဲ့ တူညီတဲ့ သိမ်းရန်တောင်းဆိုမှုကို ထပ်ပို့တာ ခွဲပါ။

**Cherry AI Preview မှာ အရင်လို စာစောင်တွေ စုပြီးသိမ်းတဲ့ Input Box ဘာလို့ မတွေ့တာလဲ။**

Preview 26 ရဲ့ .cherryailite က တစ်စောင်ချင်းသွင်းတဲ့ Form ကို ဖွင့်တယ်။ စာ၊ ပုံစံ၊ လူ၊ ပွဲ ပြောင်းရင် အဟောင်းကို ပယ်ပြီး အသစ်ပြန်စစ်တယ်။ မူလ release နဲ့ သတ်မှတ်ထားတဲ့ debug နှစ်မျိုးမှာသာ အမြန်စာရင်းအသစ်အတွက် Direct Quick Entry ဖွင့်တယ်။ အဲဒီမှာ သိမ်းထားဆဲ မူကြမ်းရှိရင် ဆက်ဖွင့်ပြီး တူညီတဲ့ တောင်းဆိုမှုနဲ့ စာရင်းကို ပြန်ပို့ရင် အရင်ပြေစာကို ပြန်ယူနိုင်တယ်။ စာသားတူရုံနဲ့ မဖယ်ဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[cherry-ai-lite-app.yml L44–54](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/.github/workflows/cherry-ai-lite-app.yml#L44-L54) · [build.gradle.kts L73–83](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/build.gradle.kts#L73-L83) · [ImportPermissionPolicy.kt L28–32](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/ImportPermissionPolicy.kt#L28-L32) · [Screens.kt L897–899](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L897-L899) · [Screens.kt L1263–1318](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1263-L1318) · [Screens.kt L1401–1442](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1401-L1442) · [DirectEntryBatchWriter.kt L157–194](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt#L157-L194)

Preview 26 · `RoomDirectEntryBatchTest.recordsRemainSeparateAndRetryIsIdempotent` ✓

အခြားဆက်စပ်ဖိုင်များ


[BetEntryControls.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/BetEntryControls.kt) · [BetEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/BetEngine.kt) · [DirectEntryJournal.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/DirectEntryJournal.kt) · [DirectEntryBatchWriter.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`FlexibleSmartInputTest` (6) · `RoomDirectEntryBatchTest` (5)

</details>

## 06 · လက်ရှိ Manual Import

Import ပါတဲ့ မူလ App မှာ ပိုင်ရှင် ရှင်းပြခဲ့တဲ့လမ်းကြောင်းအရ အမြန်စာရင်းသွင်းမှာ လူနဲ့ပွဲရွေး → Import → Viber မှာ စာဖမ်း → Preview အတည်ပြု → ဒိုင်နဲ့ ထိုးသား ပြန်စစ် → Input Box → နောက်ဆုံး အတည်ပြု။

**ခွဲခြားရမည့်အချက်** — စာဖမ်းတဲ့ chat နာမည်နဲ့ ထိုးသားနာမည် ကွာနိုင်တယ်။ ရွေးထားသူပြောင်းရင် မူလ Input Box စာတွေပါ ပြောင်းသွားမယ့် သတိပေးချက်ရှိတယ်။ Preview မှာ လက်ခံတာက မူကြမ်းအဆင့်ပါ။ Smart Import ကို ဆိုင်းထားတယ်။ ဖုန်းပေါ်မှာ ခလုတ်မြင်ရမှုကို သီးခြားစစ်ဖို့ ကျန်တယ်။

**Viber စာဖမ်းပြီး ထိုးသားပြောင်းလိုက်ရင် Input Box ထဲက အရင်စာတွေကော။**

Direct Quick Entry မှာ မူလလူနဲ့ အသစ်ရွေးသူ မတူရင် သတိပေးစာ ပေါ်တယ်။ မမှန်ရင် “ပြန်ရွေးမည်” ကို နှိပ်ပါ။ “ပြောင်းမည်” ကို နှိပ်ရင် ထည့်ထားပြီးသား မူကြမ်းတွေပါ လူသစ်ဆီ ပြောင်းမယ်။ စာဖမ်းမယ့် အစနဲ့အဆုံးကို ပိုင်ရှင်က သိတယ်။ Chat အမည်ကနေ ထိုးသားကို မခန့်မှန်းရ။ Preview မှာ ရွေးထားတာကို လက်ခံပြီးလည်း နောက်ဆုံး စာရင်းသိမ်းဖို့ ကျန်သေးတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Screens.kt L1530–1555](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1530-L1555) · [Screens.kt L1560–1572](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1560-L1572) · [DirectEntryBatchWriter.kt L62–110](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt#L62-L110)

Preview 26 · `ViberReviewOverlapPipelineTest.thirdCaptureDoesNotReuseHiddenCandidateAsCanonicalRow` ✓

အခြားဆက်စပ်ဖိုင်များ


[CherryImportAction.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryImportAction.kt) · [DirectImportPlatform.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/debug/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt) · [CaptureService.java](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/debug/java/com/myanmar/cherrydirectcapture/CaptureService.java) · [CaptureStore.java](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/debug/java/com/myanmar/cherrydirectcapture/CaptureStore.java) · [BatchActivity.java](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/debug/java/com/myanmar/cherrydirectcapture/BatchActivity.java) · [DirectEntryJournal.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/DirectEntryJournal.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`MessengerStructureTest` (24) · `ViberReviewOverlapPipelineTest` (10)

</details>

## 07 · ကန့်သတ်ချက်၊ ပိတ်ဂဏန်းနဲ့ ပြင်ဆင်ခြင်း

ဒိုင်ဘက်က ပိတ်ဂဏန်း၊ ကန့်သတ်ပမာဏနဲ့ ထိုးသားဘက်က ကန့်သတ်ချက်ကို သက်ဆိုင်ရာပွဲမှာ စစ်ပါ။ ဒိုင်တစ်ယောက်အောက်က လူအားလုံးရဲ့ စုစုပေါင်းနဲ့ သက်ဆိုင်သူတစ်ယောက်ရဲ့ စုစုပေါင်းကို သီးခြားတွက်တယ်။

**ခွဲခြားရမည့်အချက်** — အသစ်ထည့်ရာမှာ နှစ်ဖက်လုံး အောင်ရမယ်။ ပြင်တဲ့အခါ မူလစာရင်းကို နှစ်ခါမပေါင်းဘဲ တစ်ဂဏန်းချင်း မူလထက် မတိုးတဲ့ ပမာဏအတွက် ပိတ်ဂဏန်းနဲ့ ကန့်သတ်ချက်ဆိုင်ရာ ခြွင်းချက်ရှိတယ်။ တခြားစစ်ချက်တွေ ကျန်သေးတယ်။

**တခြားသူက ၈၀၀၊ ကိုယ်က ၁၀၀ သွင်းပြီးသား။ ထပ် ၁၅၀ သွင်းရင် ဘာလို့ မရတာလဲ။**

တစ်ပွဲတည်း၊ ဒိုင်တစ်ဦးတည်း၊ ဂဏန်းတူတယ်လို့ ယူထားပါ။ ကိုယ့်ဘက် ၂၅၀ က ၄၀၀ ကန့်သတ်ချက်အတွင်း ရှိပေမဲ့ ဒိုင်ဘက် ၁၀၅၀ က ၁၀၀၀ ကျော်တယ်။ မူလ ၁၀၀ ကို ၁၅၀ အဖြစ် အစားထိုးပြင်ရင်တော့ မူလစာကို အရင်နုတ်လို့ စုစုပေါင်း ၉၅၀ ဖြစ်တယ်။ နောက်မှ ဂဏန်းပိတ်ရင် မူလပမာဏအတိုင်းထားတာနဲ့ လျှော့တာကိုသာ ပိတ်ဂဏန်းနဲ့ လစ်မစ်အတွက် ခြွင်းချက်ပေးတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LedgerViewModel.kt L430–449](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt#L430-L449) · [SessionScopedLimitValidator.kt L6–30](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/SessionScopedLimitValidator.kt#L6-L30) · [EditCorrectionPolicy.kt L6–25](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/EditCorrectionPolicy.kt#L6-L25)

Preview 26 · `SessionScopedLimitValidatorTest.editsPreserveOriginalDigitWhenLaterClosed` ✓

အခြားဆက်စပ်ဖိုင်များ


[SessionScopedLimitValidator.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/SessionScopedLimitValidator.kt) · [DirectEntryBatchWriter.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt) · [Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) · [EditCorrectionPolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/EditCorrectionPolicy.kt) · [Models.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/model/Models.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`SessionScopedLimitValidatorTest` (4) · `AgentWideLimitTest` (2)

</details>

## 08 · ကော်မရှင်နဲ့ ပြန်ပေးငွေ

Home က ကော်မရှင်ကတ်မှာ အသေးစိတ်ဖွင့်ပြီး ရက်၊ ဒိုင်နဲ့ အကြိမ် စစ်ပါ။ ကော်မရှင်နဲ့ အသားတင်ကော်မရှင် မြင်ကွင်းတွေကို ခွဲပါ။ ဒိုင် → အစီရင်ခံစာမှာ ပြထားတဲ့ ကော်မရှင်က စာရင်းသွင်းစဉ် သိမ်းထားတဲ့ ပမာဏတွေကို စုထားတာပါ။

**ခွဲခြားရမည့်အချက်** — အသားတင်ကော်မရှင်အတွက် အတည်ပြုထားတဲ့ ပြန်ပေးငွေကို ထည့်တွက်ရတယ်။ မူလစာရင်း ပြောင်းထားလို့ ပြန်ပေးငွေမှတ်တမ်းနဲ့ မကိုက်ရင် ရလဒ်မသေချာကြောင်း ပြပါ။ အတည်ပြုမှတ်တမ်းဟာ တကယ်ငွေလက်ခံပြီးကြောင်း သက်သေမဟုတ်ပါ။

**အသားတင်ကော်မရှင် ဘယ်မှာကြည့်ရလဲ။ စာရင်းပြင်ပြီး ပမာဏမပေါ်တော့ရင် သုညလား။**

Home က ကော်မရှင်ကတ်မှာ “အသားတင်ရငွေ” ဆိုတဲ့ ဒုတိယစာမျက်နှာကို ပွတ်ရွေးပြီး ကတ်ကိုနှိပ်ပါ။ အရင်ရွေးထားတာ မှတ်ထားလို့ အသားတင်ကို ရောက်နေပြီးသား ဖြစ်နိုင်တယ်။ ပြန်ပေးငွေ အတည်ပြုခဲ့ချိန်က ထိုးငွေ၊ ကော်မရှင်နဲ့ လက်ရှိစာရင်း မကိုက်တော့ရင် အသားတင်ကို မတွက်ပြဘူး။ သုညလို့ မပြောဘဲ အတည်ပြုထားတဲ့ ပမာဏတွေကို ပြန်တိုက်စစ်ပါ။ ဒိုင်အစီရင်ခံစာကတော့ စာရင်းမှာသိမ်းထားတဲ့ ကော်မရှင်ကို ပေါင်းပြတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[HomeCommissionCard.kt L87–157](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/HomeCommissionCard.kt#L87-L157) · [HomeCommissionCard.kt L193–211](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/HomeCommissionCard.kt#L193-L211) · [CommissionReviewScreen.kt L49–80](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CommissionReviewScreen.kt#L49-L80) · [NetCommissionLedger.kt L26–36](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/NetCommissionLedger.kt#L26-L36) · [Daos.kt L62–94](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt#L62-L94) · [AgentLedgerReportResults.kt L251–257](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/AgentLedgerReportResults.kt#L251-L257)

Preview 26 · `NetCommissionLedgerTest.changedGrossOrStakeInvalidatesNetEvenWhenSubtractionStillFits` ✓

အခြားဆက်စပ်ဖိုင်များ


[Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) · [Daos.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt) · [NetCommissionCalculator.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/NetCommissionCalculator.kt) · [CustomerRiskAnalysisScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerRiskAnalysisScreen.kt) · [CustomerRiskReviewResults.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerRiskReviewResults.kt)

`NetCommissionCalculatorTest` (4) · `CustomerRisk50StepTest` (5)

</details>

## 09 · အစီရင်ခံစာ၊ ဘောက်ချာနဲ့ JPEG

Home → ဒိုင် သို့မဟုတ် ထိုးသား → အစီရင်ခံစာ။ သက်ဆိုင်ရာလူ၊ ကာလ၊ အကြိမ်ကို ရွေးပြီး စာရင်းကြည့်ပါ။ “စာရင်းရှင်းတမ်းထုတ်ရန်” က JPEG ထုတ်တဲ့ သီးခြားလမ်းကြောင်းပါ။ ဘောက်ချာက ရွေးထားတဲ့ စာရင်းစောင်တွေအတွက်ပါ။

**ခွဲခြားရမည့်အချက်** — မပေါက်တာနဲ့ ရလဒ်မသိသေးတာ ကွာတယ်။ ပေါက်ဂဏန်း မသိသေးတဲ့ပွဲရဲ့ ထိုးကြေးကို အရှုံးမတွက်ပါနဲ့။ မိမိရရန်၊ မိမိပေးရန်နဲ့ ထိုးသားဘက်က အနိုင်အရှုံးကို မရောပါနဲ့။ v15 မှာ AI ဖတ်နိုင်တဲ့ ထိုးသားကာလချုပ်က တစ်ကြိမ်လျှင် ၃၁ ရက်အထိပါ။

**ထိုးသားအစီရင်ခံစာနဲ့ ထုတ်ထားတဲ့ JPEG ဘာလို့ မတူတာလဲ။**

အသစ်ဝင်ရင် ထိုးသားအစီရင်ခံစာက တစ်ရက်၊ နှစ်ကြိမ်လုံးနဲ့ စတယ်။ JPEG က တစ်ပတ်၊ နှစ်ကြိမ်လုံးနဲ့ စတယ်။ “တစ်ကြိမ်စာ” ရွေးတဲ့အခါမှ မနက်ကို မူလရွေးထားတယ်။ လူ၊ ရက်အပိုင်းအခြားနဲ့ အကြိမ်ကို အရင်ညှိပါ။ ပုံထွက်ပြီး ပြန်ပေးငွေ သိမ်းတာ သီးခြား မအောင်မြင်နိုင်လို့ သတိပေးစာကို ဖတ်ပါ။ ဒိုင်ရှင်းတမ်းမှာ ရလဒ်စောင့်ဆဲ ထိုးငွေက စုစုပေါင်းထဲမှာ ပါနိုင်ပေမဲ့ ရှင်းရမယ့်ငွေထဲ မပါသေးဘူး။ ဒိုင်တစ်ဦးချင်းစီအလိုက် ပေးရန်နဲ့ ရရန်ကို ခွဲထားတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CustomerReviewScreens.kt L103–145](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerReviewScreens.kt#L103-L145) · [CustomerSettlementJpegScreen.kt L87–94](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L87-L94) · [CustomerSettlementJpegScreen.kt L148–160](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L148-L160) · [CustomerSettlementJpegScreen.kt L225–233](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L225-L233) · [CustomerSettlementJpegScreen.kt L266–276](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L266-L276) · [CustomerSettlementJpegScreen.kt L379–412](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt#L379-L412) · [AgentStatement.kt L62–104](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/AgentStatement.kt#L62-L104)

Preview 26 · `RoomAgentStatementTest.agentStatementQueriesSeparateCommissionFromDigitsAndKeepSelfIndependent` ✓

အခြားဆက်စပ်ဖိုင်များ


[DashboardScreens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/DashboardScreens.kt) · [AgentStatement.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/AgentStatement.kt) · [CustomerStatement.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/CustomerStatement.kt) · [CustomerSettlementJpegScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt) · [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`RoomAgentStatementTest` (2) · `RoomCustomerStatementTest` (1)

</details>

## 10 · LIVE၊ SET နဲ့ ပေါက်ဂဏန်း

Home က LIVE ကတ်မှာ လက်ရှိပြသချက်ကို ကြည့်တယ်။ အောက်ခြေ “ရလဒ်” မှာ ပေါက်ဂဏန်း ထည့်တာနဲ့ ကြည့်တာကို ရွေးနိုင်တယ်။ မနက်ပိုင်း SET ပြသချက်အတွက် သီးခြားစနစ်ရှိတယ်။

**ခွဲခြားရမည့်အချက်** — စခရင်မှာ မြင်ရတာ၊ နေ့စဉ်သိမ်းထားတဲ့ရလဒ်နဲ့ စာရင်းရှင်းဖို့ သိမ်းထားတဲ့ ပေါက်ဂဏန်းကို ခွဲပါ။ အလိုအလျောက်သိမ်းမှုက သက်ဆိုင်ရာရက်၊ ပိတ်ရက်၊ အကြိမ်၊ ရင်းမြစ်အချိန်နဲ့ ဂဏန်းမှန်ကန်မှုကို စစ်တယ်။ SET ကို မြင်ရုံနဲ့ အတည်ပြုပေါက်ဂဏန်း ဖြစ်မသွားဘူး။

**LIVE မှာ ပြနေပြီ။ ရှင်းတမ်းမှာ ရလဒ်စောင့်နေတုန်းလား။**

Home အောက်က “ရလဒ်” ကို နှိပ်မှ “ထီပေါက်စဉ်” ခေါင်းစဉ်နဲ့ “ပေါက်ဂဏန်းထည့်ရန်”၊ “ထီပေါက်စဉ်ကြည့်ရန်” ပေါ်တယ်။ မှန်တဲ့ ရက်နဲ့ အကြိမ်မှာ တကယ်သိမ်းထားတာကို စစ်ပါ။ မနက် SET ပြကွက်တစ်ခုတည်းနဲ့ အတည်မပြုနိုင်ဘူး။ အလိုအလျောက် သိမ်းဖို့ အချိန်၊ အချက်အလက်ဟောင်းမဟောင်း၊ ပိတ်ရက် စတာတွေ ထပ်စစ်တယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Screens.kt L694–702](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L694-L702) · [Screens.kt L1883–1887](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L1883-L1887) · [RoomWinningNumberAutoSaveBridge.kt L59–76](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/RoomWinningNumberAutoSaveBridge.kt#L59-L76) · [RoomWinningNumberAutoSavePolicy.kt L29–68](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/RoomWinningNumberAutoSavePolicy.kt#L29-L68)

Preview 26 · `RoomWinningNumberAutoSavePolicyTest.acceptsOnlyValidCurrentDayMorningAndEveningResultsAfterTheirCheckpoints` ✓

အခြားဆက်စပ်ဖိုင်များ


[LiveSchedulePolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/LiveSchedulePolicy.kt) · [SetMorningUiDisplayPolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/SetMorningUiDisplayPolicy.kt) · [RoomWinningNumberAutoSaveBridge.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/RoomWinningNumberAutoSaveBridge.kt) · [RoomWinningNumberAutoSavePolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/RoomWinningNumberAutoSavePolicy.kt) · [LiveBackgroundSyncWorker.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/live/LiveBackgroundSyncWorker.kt)

`SetMorningUiDisplayPolicyTest` (11) · `RoomWinningNumberAutoSavePolicyTest` (3)

</details>

## 11 · အတိတ်ရလဒ် ဖြည့်ခြင်း

Home → ဆက်တင်များ → အတိတ်ရလဒ်များ → “အတိတ်ရလဒ်များ အပ်ဒိတ်လုပ်ရန်”။ လုပ်ဆောင်နေချိန်မှာ ထပ်နှိပ်လို့မရဘူး။ ပြီးတဲ့အခါ ရလဒ်အကျဉ်း သို့မဟုတ် အမှားစာကို စစ်ပါ။

**ခွဲခြားရမည့်အချက်** — ပထမအဆင့်မှာ သတ်မှတ်ထားတဲ့ စသုံးရက်မတိုင်ခင် အတိတ်မှတ်တမ်းကို ဖြည့်တယ်။ စတင်ပြင်ဆင်မှု ပြီးပြီးသားဆိုရင် မနေ့အထိ လိုနေတဲ့ရလဒ်တွေကို ပြန်စစ်တယ်။ ဒီနေ့ LIVE ကို ပြန်တင်တာ၊ ကိုယ်တိုင်သတ်မှတ်တဲ့ ပိတ်ရက်ကို ပြောင်းတာနဲ့ ကွာတယ်။

**အတိတ်ရလဒ် အပ်ဒိတ်လုပ်တာ အောင်မြင်ပြီ။ မနေ့ကအထိ အကုန်ပြည့်ပြီလား။**

ပထမအကြိမ် စတင်ဖြည့်တဲ့အဆင့်ဆိုရင် လက်ရှိနှစ်ထက် သုံးနှစ်စောတဲ့နှစ် ဇန်နဝါရီ ၁ ရက်ကနေ စနစ်သတ်မှတ်တဲ့ စတင်ရက်မတိုင်မီအထိကို အရင်ဖြည့်တယ်။ နောက်အကြိမ်တွေမှာ မနေ့ကအထိ လိုနေတဲ့ရလဒ်နဲ့ အရင်သုံးခဲ့တဲ့ရက်တွေကို ပြန်စစ်တယ်။ ကိုယ်တိုင် ပိတ်ထားတဲ့မှတ်တမ်းနဲ့ အရင်းအမြစ်ချင်း မကိုက်တဲ့ပွဲတွေကို အလိုအလျောက် မဖြည့်နိုင်တာ ရှိလို့ ကျန်တာကို အကျဉ်းချုပ်မှာ စစ်ပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Screens.kt L2439–2471](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L2439-L2471) · [HistoryUpdateRecovery.kt L271–328](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/HistoryUpdateRecovery.kt#L271-L328)

Preview 26 · `HistoryUpdateRecoveryTest.firstUpdateWritesOnlyBeforeStartThenRecoveryIsMissingOnly` ✓

အခြားဆက်စပ်ဖိုင်များ


[HistoryUpdateRecovery.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/HistoryUpdateRecovery.kt) · [CherryNativeRead.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryNativeRead.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`HistoryRecoveryIntegrationTest` (1) · `HistoryUpdateRecoveryTest` (22)

</details>

## 12 · 2D Analysis

Home → 2D Analysis မှာ ရည်ညွှန်းပွဲနဲ့ နှိုင်းယှဉ်မယ့် ကာလကို စစ်ပါ။ လက်ရှိဖွင့်တဲ့ စာမျက်နှာက Historical2DTimelineScreen ဖြစ်တယ်။

**ခွဲခြားရမည့်အချက်** — ရွေးထားတဲ့ပွဲမတိုင်ခင်က အတည်ပြုထားတဲ့ အချက်အလက်တွေကိုပဲ သုံးတယ်။ ရွေးထားတဲ့ပွဲရဲ့ ကိုယ်ပိုင်ရလဒ်ကို အရင်က သိထားသလို ထည့်မတွက်ပါနဲ့။ အတိတ်က တွေ့ရှိချက်ကို နောက်ပွဲအတွက် အာမခံချက်လို့ မပြောပါနဲ့။

**Analysis မှာ ရက်ပြောင်းထားရင် Research မှာ လိုက်ပြောင်းလား။**

Analysis က ကိုယ်ရွေးထားတဲ့ ရည်ညွှန်းပွဲကို သုံးတယ်။ Research ရဲ့ စတင်ရက်ကိုတော့ မူလရည်ညွှန်းပွဲကနေ သီးခြားယူတယ်။ Tab ပြောင်းသွားလည်း လုပ်လက်စ Research အခြေအနေ ဆက်ရှိနိုင်လို့ ပြန်ယှဉ်မယ်ဆိုရင် နှစ်နေရာလုံးရဲ့ ကာလနဲ့ ဖြတ်မှတ်ကို စစ်ပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Historical2DTimelineScreen.kt L146–182](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt#L146-L182) · [Historical2DTimelineScreen.kt L350–372](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt#L350-L372)

Preview 26 · `TwoDAnalysisEngineTest.a03DistinguishesMatchedPrefixWithUnknownFollowingFromNoMatch` ✓

အခြားဆက်စပ်ဖိုင်များ


[Historical2DTimelineScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt) · [TwoDAnalysisEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/TwoDAnalysisEngine.kt)

`TwoDAnalysisEngineTest` (30) · `TwoDAnalysisLiveSummaryTest` (7)

</details>

## 13 · Research ရဲ့ နှိုင်းယှဉ်ပုံ

2D Analysis ထဲက Research မှာ ရှာချင်တဲ့ အချက်၊ ကာလ၊ အကြိမ်နဲ့ ဆက်စပ်ပုံကို ရွေးတယ်။ တစ်ရက်တည်းရဲ့ ညနေပွဲကို ကြည့်ရာမှာ မနက်ပွဲက အစပြုတယ်။ နောက်ပွဲကို ရွေးရင် အချိန်ဇယားအရ လာမယ့်ပွဲကို စစ်တယ်။

**ခွဲခြားရမည့်အချက်** — Analysis မှာ ကိုယ်တိုင်ရွေးထားတဲ့ အတိတ်ရက်ကို Research ရဲ့ အဆုံးသတ်အဖြစ် အလိုအလျောက် မယူပါနဲ့။ Research ကို defaultTarget ပေးထားတယ်။ ပိတ်ရက်ကျော်တာနဲ့ ပွဲရှိပြီး အချက်အလက်ပျောက်တာကို ခွဲပါ။

**Research မှာ တစ်လဆိုတာ လဆန်းကနေ လကုန်အထိလား။ နောက်ပွဲပျောက်နေရင်ကော။**

သတ်မှတ်ထားတဲ့ရက် အပါအဝင် နောက်ပြန် ရက် ၃၀ ကို ရွေးတယ်။ တစ်ပတ်ဆိုရင် ၇ ရက်ပါ။ နှိုင်းယှဉ်ဖို့ ဘယ်ပွဲတွေကို သုံးခွင့်ရှိသလဲဆိုတာ ဖြတ်မှတ်နဲ့ ထပ်စစ်တယ်။ နောက်ဖွင့်ပွဲအတွက် ရလဒ် မရှိသေးရင် အဲဒီအကွက်ကို ကျော်ပြီး နောက်ထပ်သိထားတဲ့ ဂဏန်းနဲ့ မဖြည့်ဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[TwoDResearchLabScreen.kt L513–529](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/TwoDResearchLabScreen.kt#L513-L529) · [TwoDResearchEngine.kt L119–224](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/TwoDResearchEngine.kt#L119-L224)

Preview 26 · `TwoDResearchEngineTest.unknownOpenSlotIsNotCompressedToNextKnownDraw` ✓

အခြားဆက်စပ်ဖိုင်များ


[Historical2DTimelineScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt) · [TwoDResearchLabScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/TwoDResearchLabScreen.kt) · [TwoDResearchEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/TwoDResearchEngine.kt)

`TwoDResearchEngineTest` (12) · `TwoDResearchHistoryAuditTest` (5)

</details>

## 14 · အောင်ချက်နဲ့ မူစာအုပ်

Home → Better Data → အောင်ချက်။ မှတ်တမ်းတင်ခဲ့တဲ့ မူ၊ သက်ဆိုင်ရာပွဲ၊ မှတ်တမ်းတင်ချိန်နဲ့ တကယ်ထွက်ခဲ့တဲ့ရလဒ်ကို ယှဉ်ပါ။

**ခွဲခြားရမည့်အချက်** — မနက်ပွဲအတွက် ရန်ကုန်အချိန် 12:00၊ ညနေပွဲအတွက် 16:30 မတိုင်မီ မှတ်ထားမှုကို စစ်တယ်။ မူတစ်ခုရဲ့ အစိတ်အပိုင်းအများကြီး တစ်ပွဲထဲ တူနေတိုင်း ပွဲအရေအတွက် မတိုးစေရ။ တိုက်စစ်နိုင်တဲ့ အထောက်အထား မရှိလျှင် အရှုံးလို့ မယူပါနဲ့။

**သင်္ချာနည်းတွေ အများကြီးမြင်ရတယ်။ အကုန်လုံး အောင်ချက်ထဲ ပါသလား။**

လက်ရှိမူနဲ့ မွေးမူမှာ သက်ဆိုင်ပြီး မဖြတ်ထားတဲ့ အတွဲတွေကို အလိုအလျောက် ယူတယ်။ သင်္ချာနည်းမှာ အမျိုးအစားအလိုက် ကိုယ်ရွေးခဲ့တဲ့ နည်းကိုပဲ ယူတယ်။ ရန်ကုန်အချိန် မနက်ပွဲ ၁၂:၀၀၊ ညနေပွဲ ၁၆:၃၀ မတိုင်ခင် မှတ်တမ်းတင်ထားတာကို စစ်ပါ။ ရလဒ်မရသေးတာကို ကျတယ်လို့ မတွက်ရ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryBetterDataScreen.kt L125–155](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBetterDataScreen.kt#L125-L155) · [CherrySuccessEngine.kt L100–125](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/CherrySuccessEngine.kt#L100-L125) · [CherryLibrarySuccessBridge.kt L14–30](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySuccessBridge.kt#L14-L30)

Preview 26 · `CherrySuccessEngineTest.snapshotKeepsRuleSourcesInputsAndOnlyExplicitMathSelections` ✓

အခြားဆက်စပ်ဖိုင်များ


[CherryLibrarySuccessBridge.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySuccessBridge.kt) · [CherrySuccessEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/CherrySuccessEngine.kt) · [CherrySuccessSnapshotStore.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/repository/CherrySuccessSnapshotStore.kt)

`CherryLibrarySuccessBridgeTest` (12) · `CherrySuccessEngineTest` (7)

</details>

## 15 · Better Data ရဲ့ ရလဒ်ရွေးချယ်ပုံ

Home → Better Data။ လက်ရှိမူ၊ မွေးမူ၊ သင်္ချာနည်း၊ အောင်ချက် ဆိုတဲ့ လေးမျိုးရှိတယ်။ မူလအနေအထားမှာ အောင်ချက်ကို ရွေးထားတယ်။

**ခွဲခြားရမည့်အချက်** — ပွဲတူအတွက် သိမ်းထားတဲ့ ပေါက်ဂဏန်း၊ နေ့စဉ်ရလဒ်၊ အတိတ်ရလဒ် အစဉ်လိုက် ဦးစားပေးတယ်။ ဦးစားပေးအမြင့်ဆုံးအဆင့်မှာပဲ ဂဏန်းတွေ ကွဲနေရင် အဲဒီပွဲကို ဖယ်ထားတယ်။ ဒီစည်းမျဉ်းကို တခြားမျက်နှာပြင်တိုင်းမှာ သုံးတယ်လို့ မယူဆပါနဲ့။

**ပွဲတစ်ပွဲတည်းအတွက် ရလဒ်နှစ်မျိုး ရှိရင် Better Data က ဘယ်ဟာယူမလဲ။**

ဖွင့်ရက်နဲ့ ဂဏန်းပုံစံမှန်တာတွေထဲမှာ ကိုယ်သိမ်းထားတဲ့ ပေါက်ဂဏန်း၊ နေ့စဉ်ရလဒ်၊ မှတ်တမ်းဟောင်း ဆိုတဲ့အစဉ်အတိုင်း ဦးစားပေးတယ်။ ဦးစားပေးအမြင့်ဆုံးအဆင့်မှာပဲ ဂဏန်းကွဲနေရင် အဲဒီပွဲကို ဖယ်ထားတယ်။ ဒီစည်းမျဉ်းကို Analysis နဲ့ Research မှာပါ တူမယ်လို့ မယူဆရ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryVerifiedHistory.kt L6–24](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/CherryVerifiedHistory.kt#L6-L24) · [CherryBetterDataScreen.kt L149–179](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBetterDataScreen.kt#L149-L179)

Preview 26 · `CherryEvidenceIntegrityTest.conflictingHighestAuthorityMissingAndWeekendClosedExcluded` ✓

အခြားဆက်စပ်ဖိုင်များ


[CherryVerifiedHistory.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/domain/CherryVerifiedHistory.kt) · [CherryBetterDataScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBetterDataScreen.kt) · [CherryV3DiscoveryPanel.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryV3DiscoveryPanel.kt) · [CherryV2DiscoveryService.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryV2DiscoveryService.kt)

`CherryBetterDataEngineTest` (22) · `CherryV32SearchOptimizationTest` (3)

</details>

## 16 · Backup နဲ့ Restore

Home → ဆက်တင်များ → ဒေတာသိမ်းဆည်းခြင်း → Backup သိမ်းရန် သို့မဟုတ် Restore ပြန်ရန်။ လက်ရှိ အရန်ဖိုင်ပုံစံမှာ ဒေတာ၊ သတ်မှတ်ထားတဲ့ ဆက်တင်နဲ့ ပရိုဖိုင်ဓာတ်ပုံတွေ ပါတယ်။

**ခွဲခြားရမည့်အချက်** — Restore က ရှိပြီးသားဒေတာကို အစားထိုးတယ်။ စကားဝှက်နဲ့ ဖိုင်ကို စစ်ပြီး အကျဉ်းချုပ်ပြတာဟာ ပြန်ထည့်ပြီးစီးတာ မဟုတ်သေးဘူး။ အောင်မြင်ကြောင်းပြပြီးရင် App ကို အပြည့်ပိတ်ပြီး ပြန်ဖွင့်ပါ။ အဲဒီမတိုင်ခင် စာရင်းမပြင်ဖို့ UI က သတိပေးတယ်။

**အဟောင်းက Backup ပြန်ထည့်ရင် ဓာတ်ပုံတွေ ဘယ်လိုဖြစ်မလဲ။**

v2 အရန်ဖိုင်မှာ ပရိုဖိုင်ဓာတ်ပုံပါနိုင်တယ်။ အရင် v1 ဖိုင်က ပုံမပါတဲ့အတွက် လက်ရှိပုံ ဆက်ကျန်မယ်လို့ မယူဆရ။ ပြန်ထည့်ရင် လက်ရှိစာရင်းကို အစားထိုးမှာဖြစ်လို့ အသစ်တစ်စောင် အရင်သိမ်းပါ။ Cherry AI စကားဝိုင်းအားလုံးပါမယ်လို့ ဒီစမ်းသပ်မှုတွေကနေ အာမမခံနိုင်ဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryBackupManager.kt L120–155](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupManager.kt#L120-L155) · [CherryBackupManager.kt L299–343](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupManager.kt#L299-L343)

Preview 26 · `CherryFullProfileRestoreTest.previousV1ArchivesStillRestoreAndClearNonexistentProfilePhotos` ✓

အခြားဆက်စပ်ဖိုင်များ


[CherryBackupSettings.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBackupSettings.kt) · [CherryBackupManager.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupManager.kt) · [CherryBackupDatabase.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupDatabase.kt) · [CherryBackupPreferences.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupPreferences.kt) · [CherryChatArchive.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryChatArchive.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`CherryFullProfileRestoreTest` (4) · `CherryBackupDatabaseTest` (2)

</details>

## 17 · Cherry AI နဲ့ Model ရွေးပုံ

AI Preview ရဲ့ Home ထိပ်က Cherry AI → Cherry AI ဆက်တင်။ အလိုအလျောက်၊ Gemma၊ GPT-OSS ကို ရွေးနိုင်တယ်။ Android က အရင်ဆုံး Gateway နဲ့ ဘာလုပ်နိုင်သလဲ စစ်တယ်။

**ခွဲခြားရမည့်အချက်** — Model ရွေးခြင်းနဲ့ လုပ်ဆောင်ခွင့်ပေးခြင်းကို ခွဲပါ။ ဒီလေ့လာမှုမတိုင်ခင် စစ်ထားတဲ့ Dev က v3 အထိ၊ Preview 26 အတွက် ပြင်ဆင်ထားတဲ့ Gateway က v15 ဖြစ်တယ်။ အဖြေမှာ လက်ရှိချိတ်ထားတဲ့ စနစ်က လုပ်နိုင်သလောက်ပဲ ပြောပါ။

**Preview အသစ်သုံးရုံနဲ့ AI က စာရင်းပြင်နိုင်ပြီလား။**

Home မှာ AI ကို ဖွင့်နိုင်တာက Preview သတ်မှတ်ချက်ပေါ် မူတည်တယ်။ သုံးနိုင်တဲ့ လုပ်ဆောင်ချက်တွေကို ဖုန်းနဲ့ ဆာဗာ နှစ်ဖက် လက်ခံတဲ့ ဗားရှင်းနဲ့ ဆုံးဖြတ်တယ်။ ဥပမာ v3 မှာ စကားဝိုင်းဟောင်း ရှာဖို့ အထောက်အပံ့ရှိပေမဲ့ စာရင်းပြင်ဖို့ လိုတဲ့ v12 အဆင့် မရသေးဘူး။ Model ရွေးရုံနဲ့ ဒီခွင့် မပြောင်းဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LedgerNav.kt L49–53](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt#L49-L53) · [Screens.kt L296–303](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt#L296-L303) · [CherryAiClient.kt L219–248](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt#L219-L248)

Preview 26 · `CherryConversationTest.previewPackageIsSeparateAndOldDebugRemainsAvailable` ✓

အခြားဆက်စပ်ဖိုင်များ


[CherryAiClient.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) · [chat.mjs](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/experiments/cherry-cloud-gateway/lite/chat.mjs) · [gateway.lite-dev.mjs](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/experiments/cherry-cloud-gateway/gateway.lite-dev.mjs) · [cherry-ai-lite-app.yml](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/.github/workflows/cherry-ai-lite-app.yml) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`CherryActivationFileTest` (3) · `CherryConversationTest` (4)

</details>

## 18 · စကားဝိုင်းနဲ့ မှတ်ဉာဏ်

Cherry AI ဆက်တင် → စကားဝိုင်းမှတ်တမ်း၊ လုပ်လက်စနဲ့ ဆုံးဖြတ်ချက်များ၊ AI မှတ်ဉာဏ် / စကားဝိုင်း Limit။ စကားဝိုင်းအသစ်ဖွင့်ရင် အဟောင်းကို သိမ်းထားပြီး အကုန်လုံး အလိုအလျောက် ပြန်မပို့ဘူး။

**ခွဲခြားရမည့်အချက်** — အရင်က ပြောခဲ့တာ၊ ကိုယ်တိုင် ပြင်ထားတဲ့ မှတ်စု၊ App ထဲက ယခုအချက်အလက်ကို ခွဲသုံးပါ။ အဟောင်းက AI အကြံပြုချက်ကို ပိုင်ရှင်အတည်ပြုချက်လို မယူရ။ လုပ်လက်စမှတ်စုရွေးတာက မပို့ရသေးတဲ့ မေးခွန်း ပြင်ဆင်ပေးတာပါ။

**စကားဝိုင်းအသစ်စရင် မပို့ရသေးတဲ့စာနဲ့ မှတ်ထားခိုင်းတာတွေကော။**

အဟောင်းထဲမှာ စကားပြောထားရင် အဟောင်းကို သိမ်းထားပြီး အသစ်ဖွင့်တယ်။ မပို့ရသေးတဲ့စာ ဆက်ရေးနိုင်တယ်။ ကိုယ်တိုင်သိမ်းထားတဲ့ မှတ်ဉာဏ်ကို သီးခြား စီမံနိုင်တယ်။ လုပ်လက်စမှတ်တမ်းက မူကြမ်းတစ်ခုကို ရွေးရင် စာရေးကွက်လွတ်ပြီး လုပ်နေတဲ့အလုပ်မရှိမှ ပြန်ဖြည့်တယ်။ ကိုယ်တိုင်ပြန်စစ်ပြီးမှ ပို့ပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryChatArchive.kt L95–112](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryChatArchive.kt#L95-L112) · [CherryAiScreen.kt L502–530](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt#L502-L530)

Preview 26 · `CherryChatArchiveTest.savedOwnerNoteSurvivesNewChatReopenAndDoesNotRequireAnotherSave` ✓

အခြားဆက်စပ်ဖိုင်များ


[CherryChatArchive.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryChatArchive.kt) · [CherryContextBudget.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryContextBudget.kt) · [CherryAiClient.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) · [CherryDiagnostic.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryDiagnostic.kt)

`CherryChatArchiveTest` (17) · `CherryDiagnosticTest` (14)

</details>

## 19 · AI ပြန်ဖြေခြင်း၊ အကြိုစစ်ခြင်းနဲ့ သိမ်းခြင်း

App အသုံးပြုပုံအတွက် ရေးထားတဲ့ မှတ်တမ်းရှာနိုင်တယ်။ ဒီဖုန်းပေါ်က လက်ရှိပမာဏအတွက် ခွင့်ပြုထားတဲ့ ဖတ်ရှုမှုရလဒ် လိုတယ်။ ပြင်ဆင်ချက်ရှိရင် အကြိုမြင်ကွင်းကို ဖတ်ပြီး ဖုန်းမှာ အတည်ပြုရတယ်။

**ခွဲခြားရမည့်အချက်** — Preview ခွင့်ပြုချက်၊ အတည်ပြုခလုတ်နှိပ်မှုနဲ့ တကယ်သိမ်းပြီးကြောင်း အထောက်အထားက သီးခြားပါ။ စစ်ဆေးနေချိန်မှာ ဒေတာပြောင်းသွားရင် ထပ်စစ်ရတယ်။ စာရင်းကြည့်ခိုင်းတာကို စာရင်းပြင်ဖို့ ခွင့်ပြုချက်လို့ မယူရ။

**Cherry က ပြင်ပေးမယ်လို့ စာပြန်ရင် စာရင်းပြောင်းပြီးပြီလား။**

စကားဝိုင်းသိမ်းတာ အောင်မြင်ပြီး မူကြမ်းတောင်းဆိုမှု တစ်ခုတည်းရှိမှ၊ လုပ်ဆောင်ချက်မှတ်တမ်း အမှားမရှိမှ အကြိုစစ်ဖို့ ဆက်သွားနိုင်တယ်။ အကြိုစစ်တဲ့အခါ ရက်၊ အကြိမ်၊ ဒိုင်၊ ထိုးသား၊ ပြင်မယ့်စာကို စစ်ပါ။ အတည်ပြုပြီး ဖုန်းပေါ်က သိမ်းဆည်းမှုရလဒ်ကို ကြည့်မှ အောင်မြင်တယ်လို့ ပြောနိုင်တယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryAiScreen.kt L294–345](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt#L294-L345) · [CherryAiClient.kt L237–248](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt#L237-L248)

Preview 26 · `CherryEntryMutationTest.exactEntryReviewEditsAndDeletesOnlyAfterConfirmationAndRecoversReceipts` ✓

အခြားဆက်စပ်ဖိုင်များ


[agent-loop.mjs](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/experiments/cherry-cloud-gateway/lite/agent-loop.mjs) · [CherryAiClient.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) · [CherryAiScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt) · [CherryEntryMutation.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryEntryMutation.kt) · [CherryNativeRead.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryNativeRead.kt) · [CherryProfileConfirmation.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryProfileConfirmation.kt)

`CherryCompoundReadTest` (4) · `CherryNativeReadTest` (11)

</details>

## 20 · အဖြေနဲ့ ချိတ်ဆက်မှုကို စစ်ခြင်း

Cherry AI ဆက်တင် → နောက်ဆုံး AI စမ်းသပ်ချက် (Diagnostics)။ စမ်းသပ်မှတ်တမ်းရှိမှ ကြည့်နိုင်တယ်။ မေးခွန်းကို ပို့နိုင်ခဲ့သလား၊ ဘာတွေရှာခဲ့သလဲ၊ ဖုန်းဘက်က ဘာပြန်ပေးခဲ့သလဲ၊ အဖြေကို သိမ်းနိုင်ခဲ့သလား ခွဲစစ်ပါ။

**ခွဲခြားရမည့်အချက်** — ချိတ်ဆက်မှု အောင်မြင်တာက အဖြေမှန်တယ်ဆိုတဲ့ သက်သေမဟုတ်ဘူး။ မေးခဲ့တဲ့ ရက်၊ ဒိုင်၊ ထိုးသားနဲ့ အကြိမ်ကို မူရင်း App စာမျက်နှာမှာ တူညီစွာရွေးပြီး ရလဒ်နှိုင်းယှဉ်ဖို့ လိုတယ်။

**Cherry အဖြေမထွက်ရင် ဘာကို ကူးပြီး ပြပေးရမလဲ။**

Cherry AI ဆက်တင်ထဲမှာ “နောက်ဆုံး AI စမ်းသပ်ချက် (Diagnostics)” ကိုဖွင့်ပြီး “ကူးယူမည်” ကို နှိပ်နိုင်တယ်။ မှတ်တမ်းရှိမှ ခလုတ်သုံးလို့ရတယ်။ ချိတ်ဆက်မှု၊ ဗားရှင်း၊ လုပ်ဆောင်ချက်အရေအတွက်နဲ့ အမှားအဆင့်တွေကို စစ်ဖို့ အသုံးဝင်တယ်။ စကားဝိုင်းအပြည့်၊ ကိုယ်ရေးအချက်အလက်၊ ချိတ်ဆက်ဖိုင် ပို့စရာမလိုဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryAiScreen.kt L494–503](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt#L494-L503) · [CherryAiScreen.kt L533–547](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt#L533-L547) · [CherryDiagnostic.kt L3–16](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryDiagnostic.kt#L3-L16)

Preview 26 · `CherryDiagnosticTest.compoundReceiptReportsCountsNotRawValues` ✓

အခြားဆက်စပ်ဖိုင်များ


[CherryAiScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt) · [CherryArchiveDialogs.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryArchiveDialogs.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) · [CherryDiagnostic.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/ce834cb96e7e06a77804be03ead993f1056ecefe/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryDiagnostic.kt)

`CherryDiagnosticTest` (14) · `QuickEntryBubbleContractTest` (5)

</details>
