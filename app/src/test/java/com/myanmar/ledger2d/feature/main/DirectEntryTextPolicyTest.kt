package com.myanmar.ledger2d.feature.main

import org.junit.Assert.*
import org.junit.Test

class DirectEntryTextPolicyTest {
    @Test fun keepsNumberAndOrdinaryTextMessages() {
        listOf("12/34/56", "၁၂/၃၄/၅၆", "78.90", "1000 + 2000",
            "နမူနာစာသား", "Video review tomorrow", "I sent a video yesterday")
            .forEach { assertFalse(it, DirectEntryTextPolicy.exclude("", it)) }
    }

    @Test fun rejectsLinksAndExplicitAttachmentLabels() {
        listOf("https://facebook.com/example", "www.example.com/a",
            "fb.watch/demo", "m.me/demo", "youtu.be/demo",
            "Voice message 0:05", "Sent a video", "Shared a photo",
            "Forward post", "Link preview")
            .forEach { assertTrue(it, DirectEntryTextPolicy.exclude("", it)) }
    }

    @Test fun recognizesMediaNodesWithoutBlockingTextViewNumbers() {
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/message_image_preview", "android.widget.ImageView", "", "Photo"))
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/photo_container", "android.widget.ImageView", "", ""))
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/message_video_preview", "android.widget.TextView", "Video", ""))
        assertFalse(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/textMessageView", "android.widget.TextView", "12/34", ""))
        assertFalse(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/avatar_image", "android.widget.ImageView", "", "Profile photo"))
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/unknown", "android.widget.TextView", "", "ဗီဒီယို"))
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "", "android.widget.ImageView", "", "", "com.viber.voip:id/message_media_container", "android.widget.FrameLayout"))
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/textMessageView", "android.widget.TextView", "Video", "",
            "com.viber.voip:id/message_media_container", "android.widget.FrameLayout"))
        assertFalse(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/textMessageView", "android.widget.TextView", "Video", "",
            "com.viber.voip:id/message_bubble", "android.widget.FrameLayout"))
        assertFalse(DirectEntryTextPolicy.exclude("", "Photo"))
        assertFalse(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/textMessageView", "android.widget.TextView", "Photo", "Photo",
            "com.viber.voip:id/message_item", "android.widget.FrameLayout"))
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/unknown", "android.view.View", "", "Link"))
        assertTrue(DirectEntryTextPolicy.isMediaNode(
            "com.viber.voip:id/unknown", "android.view.View", "", "Shared a photo"))
    }
}
