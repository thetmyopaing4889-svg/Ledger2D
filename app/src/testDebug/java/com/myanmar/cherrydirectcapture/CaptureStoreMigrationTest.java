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
    @Test public void versionFourReviewCacheIsInvalidatedAndBatchScopeIsPreserved() {
        Application app=RuntimeEnvironment.getApplication();
        File file=app.getDatabasePath("direct_import_preview.db");
        if(file.exists())assertTrue(file.delete());
        SQLiteDatabase old=SQLiteDatabase.openOrCreateDatabase(file,null);
        old.execSQL("CREATE TABLE capture_batches(id TEXT PRIMARY KEY, pkg TEXT NOT NULL, state INTEGER NOT NULL, review TEXT, chat TEXT NOT NULL DEFAULT '')");
        ContentValues row=new ContentValues();
        row.put("id","old-batch");row.put("pkg",ViberStructure.PKG);row.put("state",1);
        row.put("review","[{\"kind\":\"VIBER_MESSAGE\",\"body\":\"legacy media candidate\",\"include\":true}]");
        row.put("chat","Demo Chat");
        old.insertOrThrow("capture_batches",null,row);
        old.setVersion(4);old.close();

        CaptureStore upgraded=new CaptureStore(app);
        SQLiteDatabase db=upgraded.getWritableDatabase();
        try(Cursor c=db.rawQuery("SELECT review,chat,state FROM capture_batches WHERE id=?",new String[]{"old-batch"})) {
            assertTrue(c.moveToFirst());
            assertTrue(c.isNull(0));
            assertEquals("Demo Chat",c.getString(1));
            assertEquals(1,c.getInt(2));
        } finally {
            upgraded.close();
        }
    }
}
