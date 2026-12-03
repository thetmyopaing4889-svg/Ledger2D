package com.myanmar.cherrydirectcapture;

import android.app.Application;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import java.io.File;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application=Application.class,sdk=33,manifest=Config.NONE)
public class CaptureStoreMigrationTest {
    private void verifyUpgrade(int oldVersion,String packageName) {
        Application app=RuntimeEnvironment.getApplication();
        File file=app.getDatabasePath("direct_import_preview.db");
        if(file.exists())assertTrue(file.delete());
        SQLiteDatabase old=SQLiteDatabase.openOrCreateDatabase(file,null);
        old.execSQL("CREATE TABLE capture_batches(id TEXT PRIMARY KEY, pkg TEXT NOT NULL, state INTEGER NOT NULL, review TEXT, chat TEXT NOT NULL DEFAULT '')");
        ContentValues row=new ContentValues();
        row.put("id","old-batch");row.put("pkg",packageName);row.put("state",1);
        row.put("review","[{\"kind\":\"TEXT\",\"body\":\"manually reviewed row\",\"include\":true}]");
        row.put("chat","Demo Chat");
        old.insertOrThrow("capture_batches",null,row);
        old.setVersion(oldVersion);old.close();

        CaptureStore upgraded=new CaptureStore(app);
        SQLiteDatabase db=upgraded.getWritableDatabase();
        try(Cursor c=db.rawQuery("SELECT review,chat,state FROM capture_batches WHERE id=?",new String[]{"old-batch"})) {
            assertTrue(c.moveToFirst());
            assertFalse(c.isNull(0));
            assertTrue(c.getString(0).contains("manually reviewed row"));
            assertTrue(upgraded.legacyReview("old-batch"));
            assertEquals("Demo Chat",c.getString(1));
            assertEquals(1,c.getInt(2));
            assertEquals(7,db.getVersion());
        } finally {
            upgraded.close();
        }
    }
    @Test public void versionFourPreservesLegacyReview(){verifyUpgrade(4,ViberStructure.PKG);}
    @Test public void versionFivePreservesMessengerReview(){verifyUpgrade(5,MessengerStructure.PKG);}
    @Test public void versionSixPreservesViberManualReview(){verifyUpgrade(6,ViberStructure.PKG);}
}
