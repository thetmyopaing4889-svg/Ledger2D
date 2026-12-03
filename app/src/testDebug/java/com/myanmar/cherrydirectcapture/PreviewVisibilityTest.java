package com.myanmar.cherrydirectcapture;

import org.junit.Test;
import static org.junit.Assert.*;

public class PreviewVisibilityTest {
    @Test public void defaultPreviewOnlyShowsIncludedRows(){
        assertTrue(BatchLogic.visiblePreviewRow(true,false));
        assertFalse(BatchLogic.visiblePreviewRow(false,false));
    }
    @Test public void excludedContentRequiresExplicitOpenAndCanBeHiddenAgain(){
        assertTrue(BatchLogic.visiblePreviewRow(false,true));
        assertTrue(BatchLogic.visiblePreviewRow(true,true));
        assertFalse(BatchLogic.visiblePreviewRow(false,false));
    }
}
