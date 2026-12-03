package com.myanmar.cherrydirectcapture;

import android.app.Activity;
import android.graphics.Insets;
import android.os.Build;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;

/** Layout only: reserve actual system bars and cutout space exactly once. */
final class PreviewInsets {
    static void install(Activity activity,View root){
        // Older platform versions retain the Activity's existing decor-fitted behavior.
        if(Build.VERSION.SDK_INT<30)return;
        activity.getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            Insets keyboard=insets.getInsets(WindowInsets.Type.ime());
            applyPadding(view,bars,keyboard);
            return insets;
        });
        root.requestApplyInsets();
    }
    @android.annotation.TargetApi(30)
    static void applyPadding(View root,Insets bars,Insets keyboard){
        // Replace padding rather than accumulate it across repeated inset dispatches.
        root.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard.bottom));
    }
    static void setDarkSurface(Activity activity,boolean dark){
        if(Build.VERSION.SDK_INT<30)return;
        WindowInsetsController controller=activity.getWindow().getInsetsController();
        if(controller==null)return;
        int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        controller.setSystemBarsAppearance(dark?0:mask,mask);
    }
    private PreviewInsets(){}
}
