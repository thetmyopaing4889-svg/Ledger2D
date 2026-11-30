package com.myanmar.ledger2d.feature.main

import com.myanmar.ledger2d.core.repository.DirectEntryDraft

/** Clear unsaved input only; never invalidate an active capture or save. */
internal fun clearedDirectForm(form:DirectForm):DirectForm?{
    if(form.captureToken!=null||form.saveToken!=null||form.reviewed.isNotEmpty())return null
    val blank=DirectEntryDraft(directId(),"")
    return form.copy(drafts=listOf(blank),active=blank.id)
}
