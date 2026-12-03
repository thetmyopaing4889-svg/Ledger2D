package com.myanmar.cherrydirectcapture;

import android.app.Application;
import android.graphics.Insets;
import android.view.View;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application=Application.class,sdk=33,manifest=Config.NONE)
public class PreviewInsetsTest {
    @Test public void systemBarsReserveHeaderAndFooterWithoutAccumulating(){
        View root=new View(RuntimeEnvironment.getApplication());
        Insets bars=Insets.of(12,48,16,24);
        PreviewInsets.applyPadding(root,bars,Insets.NONE);
        PreviewInsets.applyPadding(root,bars,Insets.NONE);
        assertEquals(12,root.getPaddingLeft());
        assertEquals(48,root.getPaddingTop());
        assertEquals(16,root.getPaddingRight());
        assertEquals(24,root.getPaddingBottom());
    }
    @Test public void keyboardReplacesRatherThanAddsToNavigationInset(){
        View root=new View(RuntimeEnvironment.getApplication());
        Insets bars=Insets.of(0,48,0,24);
        PreviewInsets.applyPadding(root,bars,Insets.of(0,0,0,320));
        assertEquals(48,root.getPaddingTop());
        assertEquals(320,root.getPaddingBottom());
        PreviewInsets.applyPadding(root,bars,Insets.NONE);
        assertEquals(24,root.getPaddingBottom());
    }
    @Test public void rotatedScreenReplacesPreviousInsets(){
        View root=new View(RuntimeEnvironment.getApplication());
        PreviewInsets.applyPadding(root,Insets.of(0,48,0,24),Insets.NONE);
        PreviewInsets.applyPadding(root,Insets.of(30,0,24,0),Insets.NONE);
        assertEquals(30,root.getPaddingLeft());
        assertEquals(0,root.getPaddingTop());
        assertEquals(24,root.getPaddingRight());
        assertEquals(0,root.getPaddingBottom());
    }
}
