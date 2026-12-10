package com.myanmar.ledger2d.core.backup

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.room.Room
import com.myanmar.ledger2d.core.database.AgentEntity
import com.myanmar.ledger2d.core.database.LedgerDatabase
import com.myanmar.ledger2d.core.profile.ProfileKind
import com.myanmar.ledger2d.core.profile.ProfilePhotoStore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.time.Instant
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Full encrypted backup -> database/prefs/photos mutation -> restore and failure preflight. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[33], manifest=Config.NONE, application=Application::class)
class CherryFullProfileRestoreTest {
    private val password = "CherryBackup#2026"
    private val photoA = byteArrayOf(0xFF.toByte(),0xD8.toByte(),0xFF.toByte(),1,2,3)
    private val photoB = byteArrayOf(0xFF.toByte(),0xD8.toByte(),0xFF.toByte(),7,8,9)

    @Test fun encryptedBackupRestoresDatabasePhotoAndPreferencesTogether() = runBlocking {
        val context = RuntimeEnvironment.getApplication() as Application
        val db = Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        val mediaDir = ProfilePhotoStore.photoDirectory(context)
        val backup = File(context.cacheDir,"profile_backup_" + UUID.randomUUID() + ".cherrybackup")
        val prefs = context.getSharedPreferences("cherry_profile_restore_qa",Context.MODE_PRIVATE)
        mediaDir.deleteRecursively()
        try {
            val id = db.agentDao().upsert(AgentEntity(name="Before backup",rate=80,
                createdAt=1,updatedAt=1))
            val photo = ProfilePhotoStore(context).photoFile(ProfileKind.AGENT,id)
            photo.parentFile!!.mkdirs()
            photo.writeBytes(photoA)
            assertTrue(prefs.edit().putString("sentinel","original").commit())
            var cleanups = 0
            val manager = CherryBackupManager(context,db) { cleanups++ }
            val preview = manager.backup(Uri.fromFile(backup),password.toCharArray())
            assertTrue(preview.databaseRows > 0L)
            db.agentDao().upsert(db.agentDao().get(id)!!.copy(name="Modified after backup"))
            photo.writeBytes(photoB)
            assertTrue(prefs.edit().putString("sentinel","changed").commit())

            manager.restore(Uri.fromFile(backup),password.toCharArray())
            assertEquals("Before backup",db.agentDao().get(id)!!.name)
            assertArrayEquals(photoA,photo.readBytes())
            assertEquals("original",prefs.getString("sentinel",null))
            assertEquals(1,cleanups)
        } finally {
            prefs.edit().clear().commit()
            mediaDir.deleteRecursively()
            backup.delete()
            db.close()
        }
    }

    @Test fun tamperedEncryptedArchiveCannotAlterCurrentDatabaseOrPhotos() = runBlocking {
        val context = RuntimeEnvironment.getApplication() as Application
        val db = Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        val mediaDir = ProfilePhotoStore.photoDirectory(context)
        val backup = File(context.cacheDir,"profile_backup_" + UUID.randomUUID() + ".cherrybackup")
        val corrupt = File(context.cacheDir,"profile_corrupt_" + UUID.randomUUID() + ".cherrybackup")
        mediaDir.deleteRecursively()
        try {
            val id=db.agentDao().upsert(AgentEntity(name="Untouched",rate=90,
                createdAt=1,updatedAt=1))
            val photo=ProfilePhotoStore(context).photoFile(ProfileKind.AGENT,id)
            photo.parentFile!!.mkdirs()
            photo.writeBytes(photoA)
            var cleanups = 0
            val manager=CherryBackupManager(context,db) { cleanups++ }
            manager.backup(Uri.fromFile(backup),password.toCharArray())
            val damaged=backup.readBytes()
            damaged[damaged.size-4] = (damaged[damaged.size-4].toInt() xor 0x40).toByte()
            corrupt.writeBytes(damaged)
            assertThrows(Exception::class.java) {
                manager.restore(Uri.fromFile(corrupt),password.toCharArray())
            }
            assertEquals(0,cleanups)
            assertEquals("Untouched",db.agentDao().get(id)!!.name)
            assertArrayEquals(photoA,photo.readBytes())
        } finally {
            mediaDir.deleteRecursively()
            backup.delete()
            corrupt.delete()
            db.close()
        }
    }

    @Test fun previousV1ArchivesStillRestoreAndClearNonexistentProfilePhotos() = runBlocking {
        val context=RuntimeEnvironment.getApplication() as Application
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        val mediaDir=ProfilePhotoStore.photoDirectory(context)
        val archive=File(context.cacheDir,"profile_v1_" + UUID.randomUUID() + ".cherrybackup")
        mediaDir.deleteRecursively()
        try {
            val id=db.agentDao().upsert(AgentEntity(name="Legacy",rate=77,createdAt=1,updatedAt=1))
            val plain=ByteArrayOutputStream()
            val keepOpen = { out: ZipOutputStream -> object: FilterOutputStream(out) {
                override fun close() { flush() }
            } }
            ZipOutputStream(plain).use { zip ->
                zip.putNextEntry(ZipEntry("manifest.json"))
                zip.write(JSONObject().put("version",1)
                    .put("package","com.myanmar.ledger2d")
                    .put("created_at",Instant.now().toString())
                    .toString().toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("database.json"))
                CherryBackupDatabase.write(db.openHelper.writableDatabase,keepOpen(zip))
                zip.closeEntry()
                zip.putNextEntry(ZipEntry("preferences.json"))
                CherryBackupPreferences(context).write(keepOpen(zip))
                zip.closeEntry()
            }
            archive.outputStream().use { encrypted ->
                CherryBackupCipher.encrypt(ByteArrayInputStream(plain.toByteArray()),
                    encrypted,password.toCharArray())
            }
            db.agentDao().upsert(db.agentDao().get(id)!!.copy(name="Modified"))
            val photo=ProfilePhotoStore(context).photoFile(ProfileKind.AGENT,id)
            photo.parentFile!!.mkdirs()
            photo.writeBytes(photoB)
            CherryBackupManager(context,db).restore(Uri.fromFile(archive),password.toCharArray())
            assertEquals("Legacy",db.agentDao().get(id)!!.name)
            assertFalse(photo.exists()) // V1 has no photo entries, so no stale portraits.
        } finally {
            mediaDir.deleteRecursively()
            archive.delete()
            db.close()
        }
    }

    @Test fun pendingRestoreRecoveryRetainsOriginalDraftButCommittedRecoveryOnlyCleansDraft() = runBlocking {
        val context=RuntimeEnvironment.getApplication() as Application
        val db=Room.inMemoryDatabaseBuilder(context,LedgerDatabase::class.java)
            .allowMainThreadQueries().build()
        val marker=File(context.noBackupFilesDir,"cherry_restore.pending")
        val recovery=File(context.noBackupFilesDir,"cherry_pre_restore_recovery.zip")
        val encrypted=File(context.cacheDir,"restore_recovery_fixture.cherrybackup")
        try {
            val id=db.agentDao().upsert(AgentEntity(name="Original",rate=80,createdAt=1,updatedAt=1))
            CherryBackupManager(context,db).backup(Uri.fromFile(encrypted),password.toCharArray())
            encrypted.inputStream().use { input ->
                recovery.outputStream().use { output -> CherryBackupCipher.decrypt(input,output,password.toCharArray()) }
            }
            db.agentDao().upsert(db.agentDao().get(id)!!.copy(name="Interrupted"))
            marker.writeText("pending")
            var cleanups=0
            assertTrue(CherryBackupManager.recoverIfPending(context,db){cleanups++})
            assertEquals("Original",db.agentDao().get(id)!!.name)
            assertEquals(0,cleanups)
            db.agentDao().upsert(db.agentDao().get(id)!!.copy(name="Committed"))
            marker.writeText("committed")
            assertTrue(CherryBackupManager.recoverIfPending(context,db){cleanups++})
            assertEquals("Committed",db.agentDao().get(id)!!.name)
            assertEquals(1,cleanups)
            assertFalse(marker.exists())
        } finally {
            marker.delete()
            recovery.delete()
            encrypted.delete()
            db.close()
        }
    }
}
