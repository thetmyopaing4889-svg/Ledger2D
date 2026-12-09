package com.myanmar.ledger2d.feature.main

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regression guards for all connected profile routes, not just the input form. */
class CherryProfileIntegrationContractTest {
    private fun source(path: String) = File("src/main/java/com/myanmar/ledger2d/" + path)
        .readText(Charsets.UTF_8)
    private val screen by lazy { source("feature/main/Screens.kt") }
    private val forms by lazy { source("feature/main/CherryProfileFormUi.kt") }
    private val lists by lazy { source("feature/main/ListWorkspaceScreens.kt") }
    private val vm by lazy { source("feature/main/LedgerViewModel.kt") }
    private val store by lazy { source("core/profile/ProfilePhotoStore.kt") }
    private val archive by lazy { source("core/profile/CherryProfileArchive.kt") }
    private val backup by lazy { source("core/backup/CherryBackupManager.kt") }
    private val db by lazy { source("core/database/LedgerDatabase.kt") }

    @Test fun bothFormsUseGalleryOnlyAndDoNotRemoveGlobalQuickEntry() {
        assertTrue(screen.contains("CherryProfileFormPage("))
        assertTrue(screen.contains("ProfileKind.AGENT,id"))
        assertTrue(screen.contains("ProfileKind.CUSTOMER,id"))
        assertTrue(screen.contains("ActivityResultContracts.PickVisualMedia()"))
        assertTrue(screen.contains("PickVisualMedia.ImageOnly"))
        assertFalse(forms.contains("TakePicture"))
        assertFalse(forms.contains("CameraPermission"))
        // Profile forms now share the common inner-screen scaffold.
        // Quick Entry is provided by OperationalScaffold, not duplicated in forms.
        assertTrue(forms.contains("AppScaffold(title=title, onBack=onBack)"))
        assertTrue(screen.contains("val globalQuickEntry = LocalQuickEntryAction.current"))
        // Keep the same integration guard after moving the global FAB to an overlay.
        val scaffold = screen.substringAfter("@Composable fun OperationalScaffold(")
            .substringBefore("@Composable private fun DarkStatusBarsEffect")
        assertTrue(scaffold.contains("val quickEntry = globalQuickEntry.takeIf { includeQuickEntryFab }"))
        assertTrue(scaffold.contains("QuickEntryFab(quickEntry, Modifier.matchParentSize())"))
        assertFalse(forms.contains("includeQuickEntryFab=false"))
        assertFalse(forms.contains("includeQuickEntryFab = false"))
        assertTrue(forms.contains("onRemove: (() -> Unit)? = null"))
        assertTrue(forms.contains("photos.draftFile(pickedUri)"))
        assertTrue(forms.contains("BackHandler(onBack = onBack)"))
    }

    @Test fun saveValidationIsExplicitAndBusinessRatesDoNotChange() {
        assertTrue(screen.contains("val canSave=name.trim().isNotEmpty()"))
        assertTrue(screen.contains("id>0L||validCommission"))
        assertTrue(screen.contains("val validCommission=rate!=null"))
        assertTrue(screen.contains("vm.saveAgentWithPhoto("))
        assertTrue(screen.contains("vm.saveCustomerWithPhoto("))
        assertTrue(vm.contains("saveWithRateSchedule(entity,effectiveDate,effectiveSession,forceSessionReprice)"))
        assertTrue(vm.contains("commissionRateBasisPoints=old?.commissionRateBasisPoints?:openingRate!!"))
        assertFalse(screen.contains("ကော်မရှင်ကို 0% သတ်မှတ်လိုပါက 0 ဟု ကိုယ်တိုင်ထည့်ပါ"))
        assertTrue(forms.contains("onClick=onSave,enabled=saveEnabled"))
    }

    @Test fun galleryPhotoIsBoundToRecordAndShownInAllProfileSurfaces() {
        assertTrue(store.contains("photoDirectory(context)"))
        assertTrue(store.contains("kind.stem + \"-\" + id + \".jpg\""))
        assertTrue(store.contains("512f / max(w, h)"))
        assertTrue(store.contains("StandardCopyOption.ATOMIC_MOVE"))
        assertTrue(vm.contains("saveProfileAtomically(container.database, container.profilePhotos,"))
        assertTrue(vm.contains("ProfileKind.AGENT, photoChange"))
        assertTrue(vm.contains("ProfileKind.CUSTOMER, photoChange"))
        assertTrue(store.contains("applyReversible("))
        assertTrue(store.contains("class AppliedChange"))
        assertTrue(screen.contains("stageGallery(uri,draftKey)"))
        assertTrue(screen.contains("ProfilePhotoChange.ReplaceDraft(selectedPhoto!!)"))
        assertTrue(lists.contains("ProfileKind.AGENT,agent.id"))
        assertTrue(lists.contains("ProfileKind.CUSTOMER,customer.id"))
        assertTrue(lists.contains("ProfileKind.AGENT,id"))
        assertTrue(lists.contains("ProfileKind.CUSTOMER,id"))
        assertTrue(screen.contains("ProfileKind.AGENT,agent.id"))
        assertTrue(screen.contains("ProfileKind.CUSTOMER,customer.id"))
    }

    @Test fun encryptedBackupCarriesPhotosAndRetainsLegacyFormatSupport() {
        assertTrue(backup.contains("private const val ARCHIVE_VERSION = 2"))
        assertTrue(backup.contains("version in 1..ARCHIVE_VERSION"))
        assertTrue(backup.contains("ZipEntry(\"photos.zip\")"))
        assertTrue(backup.contains("CherryProfileArchive.write(context, KeepOpen(zip))"))
        assertTrue(backup.contains("CherryProfileArchive.read(it,staging)"))
        assertTrue(backup.contains("photosMoved=true"))
        assertTrue(backup.contains("photos.deleteRecursively()"))
        assertTrue(archive.contains("MAX_TOTAL = 128L * 1024L * 1024L"))
        assertTrue(archive.contains("validName.matches(entry.name)"))
        assertTrue(db.contains("version = 14"))
        assertTrue(db.contains("MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14).build()"))
        assertFalse(db.contains("fallbackToDestructiveMigration"))
        val migration = db.substringAfter("private val MIGRATION_12_13 =")
            .substringBefore("fun create(context:")
        assertTrue(migration.contains("Migration(12, 13)"))
        assertTrue(migration.contains("CREATE TABLE IF NOT EXISTS customer_commission_rebates"))
        assertFalse(migration.contains("DROP TABLE"))
        assertFalse(migration.contains("ALTER TABLE"))
        assertFalse(migration.contains("DELETE FROM"))
        val journalMigration = db.substringAfter("private val MIGRATION_13_14 =")
            .substringBefore("fun create(context:")
        assertTrue(journalMigration.contains("Migration(13, 14)"))
        assertTrue(journalMigration.contains("CREATE TABLE IF NOT EXISTS customer_rebate_export_operations"))
        assertFalse(journalMigration.contains("DROP TABLE"))
        assertFalse(journalMigration.contains("DELETE FROM"))
    }

    @Test fun weekColorsAndHomeGraphicsRemainIntact() {
        assertTrue(screen.contains("date in closedSet -> Color(0xFFFFE1EA)"))
        assertTrue(screen.contains("isPending -> Color(0xFFF3F0F1)"))
        assertTrue(screen.contains("morning -> Color(0xFFFFF0F5)"))
        assertTrue(screen.contains("else -> Color.White"))
        assertTrue(screen.contains("val isTodayPending = date==today && isPending"))
        assertTrue(screen.contains("if(isTodayPending) Color(0xFFEA93B0)"))
        assertTrue(screen.contains("Color(0xFFFFF3F7)"))
        assertTrue(screen.contains("else if(isPending) Color(0x2FC2185B)"))
        assertTrue(screen.contains("R.drawable.cherry_header_art"))
        assertTrue(screen.contains("R.drawable.btn_cherry_orb"))
        assertTrue(screen.contains("R.drawable.bg_live_wave"))
    }
}
