package com.myanmar.cherrydirectcapture;

import android.app.Application;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.JSONArray;
import org.json.JSONObject;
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
        old.execSQL("CREATE TABLE captures(id INTEGER PRIMARY KEY AUTOINCREMENT, pkg TEXT NOT NULL, captured INTEGER NOT NULL, payload TEXT NOT NULL)");
        String reviewEngine=oldVersion>=7?", review_engine INTEGER NOT NULL DEFAULT 0":"";
        old.execSQL("CREATE TABLE capture_batches(id TEXT PRIMARY KEY, pkg TEXT NOT NULL, state INTEGER NOT NULL, review TEXT, chat TEXT NOT NULL DEFAULT ''"+reviewEngine+")");
        ContentValues row=new ContentValues();
        row.put("id","old-batch");row.put("pkg",packageName);row.put("state",1);
        row.put("review","[{\"kind\":\"TEXT\",\"body\":\"manually reviewed row\",\"include\":true}]");
        row.put("chat","Demo Chat");
        if(oldVersion>=7)row.put("review_engine",7);
        old.insertOrThrow("capture_batches",null,row);
        old.setVersion(oldVersion);old.close();

        CaptureStore upgraded=new CaptureStore(app);
        SQLiteDatabase db=upgraded.getWritableDatabase();
        try(Cursor c=db.rawQuery("SELECT review,chat,state FROM capture_batches WHERE id=?",new String[]{"old-batch"})) {
            assertTrue(c.moveToFirst());
            assertFalse(c.isNull(0));
            assertTrue(c.getString(0).contains("manually reviewed row"));
            assertEquals(oldVersion>=7?false:true,upgraded.legacyReview("old-batch"));
            assertEquals("Demo Chat",c.getString(1));
            assertEquals(1,c.getInt(2));
            assertEquals(8,db.getVersion());
        }
        boolean diagnosticColumn=false;
        try(Cursor c=db.rawQuery("PRAGMA table_info(captures)",null)){
            while(c.moveToNext())if("diagnostic".equals(c.getString(1)))diagnosticColumn=true;
        }
        assertTrue(diagnosticColumn);
        upgraded.close();
    }
    @Test public void versionFourPreservesLegacyReview(){verifyUpgrade(4,ViberStructure.PKG);}
    @Test public void versionFivePreservesMessengerReview(){verifyUpgrade(5,MessengerStructure.PKG);}
    @Test public void versionSixPreservesViberManualReview(){verifyUpgrade(6,ViberStructure.PKG);}
    @Test public void versionSevenAddsDiagnosticsWithoutChangingCurrentReview(){verifyUpgrade(7,MessengerStructure.PKG);}

    @Test public void messengerNodeDiagnosticsRoundTripWithCapture()throws Exception{
        Application app=RuntimeEnvironment.getApplication();
        File file=app.getDatabasePath("direct_import_preview.db");
        if(file.exists())assertTrue(file.delete());
        CaptureStore store=new CaptureStore(app);
        String batch=store.beginBatch(MessengerStructure.PKG);
        JSONObject message=new JSONObject().put("messenger_scoped_v1",true).put("text","CHERRY_TEST_A")
            .put("chat_title","Dummy test chat").put("sender","Tester")
            .put("bounds",new JSONArray().put(0).put(10).put(200).put(60));
        JSONArray messages=new JSONArray().put(message);
        JSONObject diagnostic=new JSONObject().put("viewport",new JSONArray().put(0).put(0).put(400).put(800))
            .put("node_dump",new JSONArray().put(new JSONObject().put("collection_row_index",3)
                .put("node_unique_id","test-node").put("clipped_top",false)));
        assertTrue(store.canAppendCapture(batch,messages,diagnostic));
        store.saveBatchCapture(batch,MessengerStructure.PKG,messages,diagnostic);
        store.stopBatch(batch);
        JSONArray raw=store.batchRaw(batch);
        assertEquals(1,raw.length());
        JSONObject saved=raw.getJSONObject(0).getJSONObject("diagnostic");
        assertEquals(3,saved.getJSONArray("node_dump").getJSONObject(0).getInt("collection_row_index"));
        assertEquals("test-node",saved.getJSONArray("node_dump").getJSONObject(0).getString("node_unique_id"));
        store.close();
    }
}
