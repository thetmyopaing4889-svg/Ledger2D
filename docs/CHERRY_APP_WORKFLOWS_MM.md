# Cherry 2D ကို အသုံးပြုတဲ့ လမ်းကြောင်းနဲ့ အလုပ်လုပ်ပုံ

၂၀၂၆ ဒီဇင်ဘာ ၁၇ ရက် · [စစ်ထားတဲ့ source](https://github.com/thetmyopaing4889-svg/Ledger2D/tree/5b11f44aa50c41c2604b6315d7f3fea66dc68c92) · [မေးခွန်း ၃၂ ခုရဲ့ ရလဒ်](CHERRY_RETRIEVAL_CHECK_26.md) · [လုပ်ငန်းမှတ်တမ်း](CHERRY_AI_PROGRESS.md)

ဒီမှတ်တမ်းက Preview 26 အထိ မျက်နှာပြင်၊ စည်းမျဉ်းနဲ့ ဒေတာသိမ်းပုံတွေကို code ကနေ လိုက်ဖတ်ထားတဲ့ ပထမအကြိမ် လေ့လာချက်ပါ။ အပိုင်း ၆ မှာ ပိုင်ရှင်ကိုယ်တိုင် ရှင်းပြထားတဲ့ သုံးစွဲပုံ ပါတယ်။ ကျန်လမ်းကြောင်းတွေကို ဖုန်းပေါ်မှာ လက်တွေ့အတည်ပြုဖို့ ကျန်တယ်။ အောက်မှာ ရည်ညွှန်းထားတဲ့ စမ်းသပ်မှုအမည်တွေကို Preview 26 ရဲ့ ရလဒ်ဖိုင်တွေနဲ့ တိုက်စစ်ထားတယ်။ စမ်းသပ်မှုတစ်ခုချင်းက စာမျက်နှာတစ်ခုလုံးကို လွှမ်းခြုံတယ်လို့ မယူရ။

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

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LedgerApplication.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/LedgerApplication.kt) · [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) · [build.gradle.kts](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/build.gradle.kts) · [cherry-ai-lite-app.yml](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/.github/workflows/cherry-ai-lite-app.yml)

`StableReleaseImportContractTest` (3) · `WorkingContextStoreTest` (8)

</details>

## 02 · သွင်းထားတဲ့စာရင်းကို ပြန်ရှာခြင်း

Home → ထိုးသား → သွင်းထားသောစာရင်း။ ဒိုင်၊ ထိုးသား၊ ရက်နဲ့ အကြိမ် ရွေးထားတာကို စစ်ပါ။ စာရင်းတစ်စောင်မှာ မူလစာနဲ့ သိမ်းချိန်က နှုန်းတွေရှိပြီး ဂဏန်းလိုင်းတွေက အဲဒီစာရင်းနဲ့ ချိတ်ထားတယ်။

**ခွဲခြားရမည့်အချက်** — လက်ရှိ ဒိုင်ပြောင်းထားရင် အရင်စာရင်းကို မူလသိမ်းထားတဲ့ ဒိုင်အောက်မှာ စစ်ပါ။ နာမည်တူသူတွေကို ID ခွဲခြားပြီးမှ စာရင်းဖတ်ပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LedgerDatabase.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/database/LedgerDatabase.kt) · [Entities.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/database/Entities.kt) · [Daos.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt) · [CherryScopedLedgerRead.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryScopedLedgerRead.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`RoomDrawLedgerTest` (5) · `CherryNativeReadTest` (11)

</details>

## 03 · မူလရက်နဲ့ အကြိမ် ရွေးပုံ

Home မှာ မြင်ရတဲ့ ယနေ့ရက်နဲ့ အလုပ်လုပ်နေတဲ့ ရက်ကို အရင်ခွဲပါ။ ပုံမှန်အလုပ်လုပ်ရက်မှာ အသစ်စဖွင့်ရင် ဖုန်းရဲ့ ဒေသစံတော်ချိန် 12:01 မတိုင်မီ မနက်၊ 16:30 မတိုင်မီ ညနေ၊ ထို့နောက် နောက်အလုပ်လုပ်ရက် မနက်ကို ရွေးတယ်။ ပိတ်ရက်နဲ့ စနေ၊ တနင်္ဂနွေကို ကျော်တယ်။

**ခွဲခြားရမည့်အချက်** — ဒီနေ့မနက်အတွက် ပုံမှန်စာရင်းသွင်းချိန်က 12:00 မှာ ပိတ်တယ်။ 12:00–12:01 အတွင်း မနက်ပွဲ ပြနေသေးတာက အသစ်သွင်းခွင့် ရှိတယ်လို့ မဆိုလိုဘူး။ ကိုယ်တိုင်ရွေးထားတဲ့ပွဲနဲ့ အသစ်စဖွင့်ချိန်တန်ဖိုးကိုလည်း ခွဲပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[DrawSchedule.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/DrawSchedule.kt) · [WorkingContext.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/design/WorkingContext.kt) · [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) · [QuickEntryBubble.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/QuickEntryBubble.kt) · [LiveSchedulePolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/live/LiveSchedulePolicy.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) · [DirectEntryBatchWriter.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt)

`DrawScheduleTest` (10) · `WorkingContextStoreTest` (8)

</details>

## 04 · ဒိုင်၊ ထိုးသားနဲ့ နှုန်းထား

Home မှာ ဒိုင်အသစ် သို့မဟုတ် ထိုးသားအသစ်ကို ရွေးနိုင်တယ်။ ထိုးသားအသစ်အတွက် ဆိုင်ရာဒိုင်ကို အရင်ရွေးတယ်။ ရှိပြီးသားအချက်အလက်ကို သက်ဆိုင်ရာစာရင်းကနေ ပြန်ဖွင့်နိုင်တယ်။

**ခွဲခြားရမည့်အချက်** — ဒိုင်နှုန်းကို ဘယ်ရက်၊ ဘယ်အကြိမ်က စသုံးမလဲ စစ်ပါ။ ပွဲတစ်ပွဲကိုသာ ပြင်တာနဲ့ နောက်ပွဲတွေအတွက်ပါ ပြောင်းတာ ကွာတယ်။ ထိုးသားကော်မရှင်ကို ပွဲသီးသန့်နှုန်း၊ အဲဒီပွဲအထိ သက်ရောက်နေတဲ့နှုန်း၊ မူလနှုန်း အစဉ်လိုက် ရှာတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LedgerViewModel.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerViewModel.kt) · [ProfilePhotoTransaction.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/profile/ProfilePhotoTransaction.kt) · [Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) · [CherryProfileConfirmation.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryProfileConfirmation.kt)

`AtomicProfileSaveTest` (3) · `RoomSessionRepricingTest` (2)

</details>

## 05 · အမြန်စာရင်းသွင်းခြင်း

Home အောက်ဘက် အလယ်ခလုတ် → ဒိုင်၊ ထိုးသား၊ ရက်၊ အကြိမ် → Input Box မှာ စာရေး → အကြိုစစ် → အတည်ပြု။ မျက်နှာပြင်က “အထူး” ကို code မှာ MANUAL လို့ သုံးထားတယ်။

**ခွဲခြားရမည့်အချက်** — စာတစ်စောင်ချင်း ခွဲဖတ်ပြီး အစုလိုက် ကန့်သတ်ချက်စစ်တယ်။ အမှားပါတဲ့စာကို အရင်ပြင်ရတယ်။ သိမ်းချိန်မှာ ထပ်စစ်ပြီး အတည်ပြုမှတ်တမ်းနဲ့ စာရင်းကို အတူသိမ်းတယ်။ တူတဲ့စာနှစ်စောင်နဲ့ တူညီတဲ့ သိမ်းရန်တောင်းဆိုမှုကို ထပ်ပို့တာ ခွဲပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[BetEntryControls.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/BetEntryControls.kt) · [BetEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/BetEngine.kt) · [DirectEntryJournal.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/DirectEntryJournal.kt) · [DirectEntryBatchWriter.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`FlexibleSmartInputTest` (6) · `RoomDirectEntryBatchTest` (5)

</details>

## 06 · လက်ရှိ Manual Import

ပိုင်ရှင် ရှင်းပြခဲ့တဲ့လမ်းကြောင်းအရ အမြန်စာရင်းသွင်းမှာ လူနဲ့ပွဲရွေး → Import → Viber မှာ စာဖမ်း → Preview အတည်ပြု → ဒိုင်နဲ့ ထိုးသား ပြန်စစ် → Input Box → နောက်ဆုံး အတည်ပြု။

**ခွဲခြားရမည့်အချက်** — စာဖမ်းတဲ့ chat နာမည်နဲ့ ထိုးသားနာမည် ကွာနိုင်တယ်။ ရွေးထားသူပြောင်းရင် မူလ Input Box စာတွေပါ ပြောင်းသွားမယ့် သတိပေးချက်ရှိတယ်။ Preview မှာ လက်ခံတာက မူကြမ်းအဆင့်ပါ။ Smart Import ကို ဆိုင်းထားတယ်။ ဖုန်းပေါ်မှာ ခလုတ်မြင်ရမှုကို သီးခြားစစ်ဖို့ ကျန်တယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryImportAction.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryImportAction.kt) · [DirectImportPlatform.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/debug/java/com/myanmar/cherrydirectcapture/DirectImportPlatform.kt) · [CaptureService.java](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/debug/java/com/myanmar/cherrydirectcapture/CaptureService.java) · [CaptureStore.java](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/debug/java/com/myanmar/cherrydirectcapture/CaptureStore.java) · [BatchActivity.java](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/debug/java/com/myanmar/cherrydirectcapture/BatchActivity.java) · [DirectEntryJournal.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/DirectEntryJournal.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`MessengerStructureTest` (24) · `ViberReviewOverlapPipelineTest` (10)

</details>

## 07 · ကန့်သတ်ချက်၊ ပိတ်ဂဏန်းနဲ့ ပြင်ဆင်ခြင်း

ဒိုင်ဘက်က ပိတ်ဂဏန်း၊ ကန့်သတ်ပမာဏနဲ့ ထိုးသားဘက်က ကန့်သတ်ချက်ကို သက်ဆိုင်ရာပွဲမှာ စစ်ပါ။ ဒိုင်တစ်ယောက်အောက်က လူအားလုံးရဲ့ စုစုပေါင်းနဲ့ သက်ဆိုင်သူတစ်ယောက်ရဲ့ စုစုပေါင်းကို သီးခြားတွက်တယ်။

**ခွဲခြားရမည့်အချက်** — အသစ်ထည့်ရာမှာ နှစ်ဖက်လုံး အောင်ရမယ်။ ပြင်တဲ့အခါ မူလစာရင်းကို နှစ်ခါမပေါင်းဘဲ တစ်ဂဏန်းချင်း မူလထက် မတိုးတဲ့ ပမာဏအတွက် ပိတ်ဂဏန်းနဲ့ ကန့်သတ်ချက်ဆိုင်ရာ ခြွင်းချက်ရှိတယ်။ တခြားစစ်ချက်တွေ ကျန်သေးတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[SessionScopedLimitValidator.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/SessionScopedLimitValidator.kt) · [DirectEntryBatchWriter.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/DirectEntryBatchWriter.kt) · [Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) · [EditCorrectionPolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/EditCorrectionPolicy.kt) · [Models.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/model/Models.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`SessionScopedLimitValidatorTest` (4) · `AgentWideLimitTest` (2)

</details>

## 08 · ကော်မရှင်နဲ့ ပြန်ပေးငွေ

Home က ကော်မရှင်ကတ်မှာ အသေးစိတ်ဖွင့်ပြီး ရက်၊ ဒိုင်နဲ့ အကြိမ် စစ်ပါ။ ကော်မရှင်နဲ့ အသားတင်ကော်မရှင် မြင်ကွင်းတွေကို ခွဲပါ။ ဒိုင် → အစီရင်ခံစာမှာ ပြထားတဲ့ ကော်မရှင်က စာရင်းသွင်းစဉ် သိမ်းထားတဲ့ ပမာဏတွေကို စုထားတာပါ။

**ခွဲခြားရမည့်အချက်** — အသားတင်ကော်မရှင်အတွက် အတည်ပြုထားတဲ့ ပြန်ပေးငွေကို ထည့်တွက်ရတယ်။ မူလစာရင်း ပြောင်းထားလို့ ပြန်ပေးငွေမှတ်တမ်းနဲ့ မကိုက်ရင် ရလဒ်မသေချာကြောင်း ပြပါ။ အတည်ပြုမှတ်တမ်းဟာ တကယ်ငွေလက်ခံပြီးကြောင်း သက်သေမဟုတ်ပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Repositories.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/Repositories.kt) · [Daos.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/database/Daos.kt) · [NetCommissionCalculator.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/NetCommissionCalculator.kt) · [CustomerRiskAnalysisScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerRiskAnalysisScreen.kt) · [CustomerRiskReviewResults.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerRiskReviewResults.kt)

`NetCommissionCalculatorTest` (4) · `CustomerRisk50StepTest` (5)

</details>

## 09 · အစီရင်ခံစာ၊ ဘောက်ချာနဲ့ JPEG

Home → ဒိုင် သို့မဟုတ် ထိုးသား → အစီရင်ခံစာ။ သက်ဆိုင်ရာလူ၊ ကာလ၊ အကြိမ်ကို ရွေးပြီး စာရင်းကြည့်ပါ။ “စာရင်းရှင်းတမ်းထုတ်ရန်” က JPEG ထုတ်တဲ့ သီးခြားလမ်းကြောင်းပါ။ ဘောက်ချာက ရွေးထားတဲ့ စာရင်းစောင်တွေအတွက်ပါ။

**ခွဲခြားရမည့်အချက်** — မပေါက်တာနဲ့ ရလဒ်မသိသေးတာ ကွာတယ်။ ပေါက်ဂဏန်း မသိသေးတဲ့ပွဲရဲ့ ထိုးကြေးကို အရှုံးမတွက်ပါနဲ့။ မိမိရရန်၊ မိမိပေးရန်နဲ့ ထိုးသားဘက်က အနိုင်အရှုံးကို မရောပါနဲ့။ v15 မှာ AI ဖတ်နိုင်တဲ့ ထိုးသားကာလချုပ်က တစ်ကြိမ်လျှင် ၃၁ ရက်အထိပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[DashboardScreens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/DashboardScreens.kt) · [AgentStatement.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/AgentStatement.kt) · [CustomerStatement.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/CustomerStatement.kt) · [CustomerSettlementJpegScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CustomerSettlementJpegScreen.kt) · [LedgerNav.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/LedgerNav.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`RoomAgentStatementTest` (2) · `RoomCustomerStatementTest` (1)

</details>

## 10 · LIVE၊ SET နဲ့ ပေါက်ဂဏန်း

Home က LIVE ကတ်မှာ လက်ရှိပြသချက်ကို ကြည့်တယ်။ အောက်ခြေ “ရလဒ်” မှာ ပေါက်ဂဏန်း ထည့်တာနဲ့ ကြည့်တာကို ရွေးနိုင်တယ်။ မနက်ပိုင်း SET ပြသချက်အတွက် သီးခြားစနစ်ရှိတယ်။

**ခွဲခြားရမည့်အချက်** — စခရင်မှာ မြင်ရတာ၊ နေ့စဉ်သိမ်းထားတဲ့ရလဒ်နဲ့ စာရင်းရှင်းဖို့ သိမ်းထားတဲ့ ပေါက်ဂဏန်းကို ခွဲပါ။ အလိုအလျောက်သိမ်းမှုက သက်ဆိုင်ရာရက်၊ ပိတ်ရက်၊ အကြိမ်၊ ရင်းမြစ်အချိန်နဲ့ ဂဏန်းမှန်ကန်မှုကို စစ်တယ်။ SET ကို မြင်ရုံနဲ့ အတည်ပြုပေါက်ဂဏန်း ဖြစ်မသွားဘူး။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[LiveSchedulePolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/live/LiveSchedulePolicy.kt) · [SetMorningUiDisplayPolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/live/SetMorningUiDisplayPolicy.kt) · [RoomWinningNumberAutoSaveBridge.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/live/RoomWinningNumberAutoSaveBridge.kt) · [RoomWinningNumberAutoSavePolicy.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/live/RoomWinningNumberAutoSavePolicy.kt) · [LiveBackgroundSyncWorker.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/live/LiveBackgroundSyncWorker.kt)

`SetMorningUiDisplayPolicyTest` (11) · `RoomWinningNumberAutoSavePolicyTest` (3)

</details>

## 11 · အတိတ်ရလဒ် ဖြည့်ခြင်း

Home → ဆက်တင်များ → အတိတ်ရလဒ်များ → “အတိတ်ရလဒ်များ အပ်ဒိတ်လုပ်ရန်”။ လုပ်ဆောင်နေချိန်မှာ ထပ်နှိပ်လို့မရဘူး။ ပြီးတဲ့အခါ ရလဒ်အကျဉ်း သို့မဟုတ် အမှားစာကို စစ်ပါ။

**ခွဲခြားရမည့်အချက်** — ပထမအဆင့်မှာ သတ်မှတ်ထားတဲ့ စသုံးရက်မတိုင်ခင် အတိတ်မှတ်တမ်းကို ဖြည့်တယ်။ စတင်ပြင်ဆင်မှု ပြီးပြီးသားဆိုရင် မနေ့အထိ လိုနေတဲ့ရလဒ်တွေကို ပြန်စစ်တယ်။ ဒီနေ့ LIVE ကို ပြန်တင်တာ၊ ကိုယ်တိုင်သတ်မှတ်တဲ့ ပိတ်ရက်ကို ပြောင်းတာနဲ့ ကွာတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[HistoryUpdateRecovery.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/HistoryUpdateRecovery.kt) · [CherryNativeRead.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryNativeRead.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`HistoryRecoveryIntegrationTest` (1) · `HistoryUpdateRecoveryTest` (22)

</details>

## 12 · 2D Analysis

Home → 2D Analysis မှာ ရည်ညွှန်းပွဲနဲ့ နှိုင်းယှဉ်မယ့် ကာလကို စစ်ပါ။ လက်ရှိဖွင့်တဲ့ စာမျက်နှာက Historical2DTimelineScreen ဖြစ်တယ်။

**ခွဲခြားရမည့်အချက်** — ရွေးထားတဲ့ပွဲမတိုင်ခင်က အတည်ပြုထားတဲ့ အချက်အလက်တွေကိုပဲ သုံးတယ်။ ရွေးထားတဲ့ပွဲရဲ့ ကိုယ်ပိုင်ရလဒ်ကို အရင်က သိထားသလို ထည့်မတွက်ပါနဲ့။ အတိတ်က တွေ့ရှိချက်ကို နောက်ပွဲအတွက် အာမခံချက်လို့ မပြောပါနဲ့။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Historical2DTimelineScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt) · [TwoDAnalysisEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/TwoDAnalysisEngine.kt)

`TwoDAnalysisEngineTest` (30) · `TwoDAnalysisLiveSummaryTest` (7)

</details>

## 13 · Research ရဲ့ နှိုင်းယှဉ်ပုံ

2D Analysis ထဲက Research မှာ ရှာချင်တဲ့ အချက်၊ ကာလ၊ အကြိမ်နဲ့ ဆက်စပ်ပုံကို ရွေးတယ်။ တစ်ရက်တည်းရဲ့ ညနေပွဲကို ကြည့်ရာမှာ မနက်ပွဲက အစပြုတယ်။ နောက်ပွဲကို ရွေးရင် အချိန်ဇယားအရ လာမယ့်ပွဲကို စစ်တယ်။

**ခွဲခြားရမည့်အချက်** — Analysis မှာ ကိုယ်တိုင်ရွေးထားတဲ့ အတိတ်ရက်ကို Research ရဲ့ အဆုံးသတ်အဖြစ် အလိုအလျောက် မယူပါနဲ့။ Research ကို defaultTarget ပေးထားတယ်။ ပိတ်ရက်ကျော်တာနဲ့ ပွဲရှိပြီး အချက်အလက်ပျောက်တာကို ခွဲပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[Historical2DTimelineScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Historical2DTimelineScreen.kt) · [TwoDResearchLabScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/TwoDResearchLabScreen.kt) · [TwoDResearchEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/TwoDResearchEngine.kt)

`TwoDResearchEngineTest` (12) · `TwoDResearchHistoryAuditTest` (5)

</details>

## 14 · အောင်ချက်နဲ့ မူစာအုပ်

Home → Better Data → အောင်ချက်။ မှတ်တမ်းတင်ခဲ့တဲ့ မူ၊ သက်ဆိုင်ရာပွဲ၊ မှတ်တမ်းတင်ချိန်နဲ့ တကယ်ထွက်ခဲ့တဲ့ရလဒ်ကို ယှဉ်ပါ။

**ခွဲခြားရမည့်အချက်** — မနက်ပွဲအတွက် ရန်ကုန်အချိန် 12:00၊ ညနေပွဲအတွက် 16:30 မတိုင်မီ မှတ်ထားမှုကို စစ်တယ်။ မူတစ်ခုရဲ့ အစိတ်အပိုင်းအများကြီး တစ်ပွဲထဲ တူနေတိုင်း ပွဲအရေအတွက် မတိုးစေရ။ တိုက်စစ်နိုင်တဲ့ အထောက်အထား မရှိလျှင် အရှုံးလို့ မယူပါနဲ့။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryLibrarySuccessBridge.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryLibrarySuccessBridge.kt) · [CherrySuccessEngine.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/CherrySuccessEngine.kt) · [CherrySuccessSnapshotStore.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/repository/CherrySuccessSnapshotStore.kt)

`CherryLibrarySuccessBridgeTest` (12) · `CherrySuccessEngineTest` (7)

</details>

## 15 · Better Data ရဲ့ ရလဒ်ရွေးချယ်ပုံ

Home → Better Data။ လက်ရှိမူ၊ မွေးမူ၊ သင်္ချာနည်း၊ အောင်ချက် ဆိုတဲ့ လေးမျိုးရှိတယ်။ မူလအနေအထားမှာ အောင်ချက်ကို ရွေးထားတယ်။

**ခွဲခြားရမည့်အချက်** — ပွဲတူအတွက် သိမ်းထားတဲ့ ပေါက်ဂဏန်း၊ နေ့စဉ်ရလဒ်၊ အတိတ်ရလဒ် အစဉ်လိုက် ဦးစားပေးတယ်။ ဦးစားပေးအမြင့်ဆုံးအဆင့်မှာပဲ ဂဏန်းတွေ ကွဲနေရင် အဲဒီပွဲကို ဖယ်ထားတယ်။ ဒီစည်းမျဉ်းကို တခြားမျက်နှာပြင်တိုင်းမှာ သုံးတယ်လို့ မယူဆပါနဲ့။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryVerifiedHistory.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/domain/CherryVerifiedHistory.kt) · [CherryBetterDataScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBetterDataScreen.kt) · [CherryV3DiscoveryPanel.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryV3DiscoveryPanel.kt) · [CherryV2DiscoveryService.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryV2DiscoveryService.kt)

`CherryBetterDataEngineTest` (22) · `CherryV32SearchOptimizationTest` (3)

</details>

## 16 · Backup နဲ့ Restore

Home → ဆက်တင်များ → ဒေတာသိမ်းဆည်းခြင်း → Backup သိမ်းရန် သို့မဟုတ် Restore ပြန်ရန်။ လက်ရှိ အရန်ဖိုင်ပုံစံမှာ ဒေတာ၊ သတ်မှတ်ထားတဲ့ ဆက်တင်နဲ့ ပရိုဖိုင်ဓာတ်ပုံတွေ ပါတယ်။

**ခွဲခြားရမည့်အချက်** — Restore က ရှိပြီးသားဒေတာကို အစားထိုးတယ်။ စကားဝှက်နဲ့ ဖိုင်ကို စစ်ပြီး အကျဉ်းချုပ်ပြတာဟာ ပြန်ထည့်ပြီးစီးတာ မဟုတ်သေးဘူး။ အောင်မြင်ကြောင်းပြပြီးရင် App ကို အပြည့်ပိတ်ပြီး ပြန်ဖွင့်ပါ။ အဲဒီမတိုင်ခင် စာရင်းမပြင်ဖို့ UI က သတိပေးတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryBackupSettings.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/CherryBackupSettings.kt) · [CherryBackupManager.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupManager.kt) · [CherryBackupDatabase.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupDatabase.kt) · [CherryBackupPreferences.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/core/backup/CherryBackupPreferences.kt) · [CherryChatArchive.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryChatArchive.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`CherryFullProfileRestoreTest` (4) · `CherryBackupDatabaseTest` (2)

</details>

## 17 · Cherry AI နဲ့ Model ရွေးပုံ

AI Preview ရဲ့ Home ထိပ်က Cherry AI → Cherry AI ဆက်တင်။ အလိုအလျောက်၊ Gemma၊ GPT-OSS ကို ရွေးနိုင်တယ်။ Android က အရင်ဆုံး Gateway နဲ့ ဘာလုပ်နိုင်သလဲ စစ်တယ်။

**ခွဲခြားရမည့်အချက်** — Model ရွေးခြင်းနဲ့ လုပ်ဆောင်ခွင့်ပေးခြင်းကို ခွဲပါ။ ဒီလေ့လာမှုမတိုင်ခင် စစ်ထားတဲ့ Dev က v3 အထိ၊ Preview 26 အတွက် ပြင်ဆင်ထားတဲ့ Gateway က v15 ဖြစ်တယ်။ အဖြေမှာ လက်ရှိချိတ်ထားတဲ့ စနစ်က လုပ်နိုင်သလောက်ပဲ ပြောပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryAiClient.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) · [chat.mjs](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/experiments/cherry-cloud-gateway/lite/chat.mjs) · [gateway.lite-dev.mjs](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/experiments/cherry-cloud-gateway/gateway.lite-dev.mjs) · [cherry-ai-lite-app.yml](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/.github/workflows/cherry-ai-lite-app.yml) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt)

`CherryActivationFileTest` (3) · `CherryConversationTest` (4)

</details>

## 18 · စကားဝိုင်းနဲ့ မှတ်ဉာဏ်

Cherry AI ဆက်တင် → စကားဝိုင်းမှတ်တမ်း၊ လုပ်လက်စနဲ့ ဆုံးဖြတ်ချက်များ၊ AI မှတ်ဉာဏ် / စကားဝိုင်း Limit။ စကားဝိုင်းအသစ်ဖွင့်ရင် အဟောင်းကို သိမ်းထားပြီး အကုန်လုံး အလိုအလျောက် ပြန်မပို့ဘူး။

**ခွဲခြားရမည့်အချက်** — အရင်က ပြောခဲ့တာ၊ ကိုယ်တိုင် ပြင်ထားတဲ့ မှတ်စု၊ App ထဲက ယခုအချက်အလက်ကို ခွဲသုံးပါ။ အဟောင်းက AI အကြံပြုချက်ကို ပိုင်ရှင်အတည်ပြုချက်လို မယူရ။ လုပ်လက်စမှတ်စုရွေးတာက မပို့ရသေးတဲ့ မေးခွန်း ပြင်ဆင်ပေးတာပါ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryChatArchive.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryChatArchive.kt) · [CherryContextBudget.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryContextBudget.kt) · [CherryAiClient.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) · [CherryDiagnostic.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryDiagnostic.kt)

`CherryChatArchiveTest` (17) · `CherryDiagnosticTest` (14)

</details>

## 19 · AI ပြန်ဖြေခြင်း၊ အကြိုစစ်ခြင်းနဲ့ သိမ်းခြင်း

App အသုံးပြုပုံအတွက် ရေးထားတဲ့ မှတ်တမ်းရှာနိုင်တယ်။ ဒီဖုန်းပေါ်က လက်ရှိပမာဏအတွက် ခွင့်ပြုထားတဲ့ ဖတ်ရှုမှုရလဒ် လိုတယ်။ ပြင်ဆင်ချက်ရှိရင် အကြိုမြင်ကွင်းကို ဖတ်ပြီး ဖုန်းမှာ အတည်ပြုရတယ်။

**ခွဲခြားရမည့်အချက်** — Preview ခွင့်ပြုချက်၊ အတည်ပြုခလုတ်နှိပ်မှုနဲ့ တကယ်သိမ်းပြီးကြောင်း အထောက်အထားက သီးခြားပါ။ စစ်ဆေးနေချိန်မှာ ဒေတာပြောင်းသွားရင် ထပ်စစ်ရတယ်။ စာရင်းကြည့်ခိုင်းတာကို စာရင်းပြင်ဖို့ ခွင့်ပြုချက်လို့ မယူရ။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[agent-loop.mjs](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/experiments/cherry-cloud-gateway/lite/agent-loop.mjs) · [CherryAiClient.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiClient.kt) · [CherryAiScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt) · [CherryEntryMutation.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryEntryMutation.kt) · [CherryNativeRead.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryNativeRead.kt) · [CherryProfileConfirmation.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryProfileConfirmation.kt)

`CherryCompoundReadTest` (4) · `CherryNativeReadTest` (11)

</details>

## 20 · အဖြေနဲ့ ချိတ်ဆက်မှုကို စစ်ခြင်း

Cherry AI ဆက်တင် → နောက်ဆုံး AI စမ်းသပ်ချက် (Diagnostics)။ စမ်းသပ်မှတ်တမ်းရှိမှ ကြည့်နိုင်တယ်။ မေးခွန်းကို ပို့နိုင်ခဲ့သလား၊ ဘာတွေရှာခဲ့သလဲ၊ ဖုန်းဘက်က ဘာပြန်ပေးခဲ့သလဲ၊ အဖြေကို သိမ်းနိုင်ခဲ့သလား ခွဲစစ်ပါ။

**ခွဲခြားရမည့်အချက်** — ချိတ်ဆက်မှု အောင်မြင်တာက အဖြေမှန်တယ်ဆိုတဲ့ သက်သေမဟုတ်ဘူး။ မေးခဲ့တဲ့ ရက်၊ ဒိုင်၊ ထိုးသားနဲ့ အကြိမ်ကို မူရင်း App စာမျက်နှာမှာ တူညီစွာရွေးပြီး ရလဒ်နှိုင်းယှဉ်ဖို့ လိုတယ်။

<details>
<summary>စစ်ထားတဲ့ code နဲ့ ဆက်စပ်စမ်းသပ်မှုများ</summary>

[CherryAiScreen.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryAiScreen.kt) · [CherryArchiveDialogs.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryArchiveDialogs.kt) · [Screens.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/main/Screens.kt) · [CherryDiagnostic.kt](https://github.com/thetmyopaing4889-svg/Ledger2D/blob/5b11f44aa50c41c2604b6315d7f3fea66dc68c92/app/src/main/java/com/myanmar/ledger2d/feature/cherryai/CherryDiagnostic.kt)

`CherryDiagnosticTest` (14) · `QuickEntryBubbleContractTest` (5)

</details>
