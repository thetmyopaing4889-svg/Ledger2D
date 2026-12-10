package com.myanmar.ledger2d.feature.main

/** The entry form is active only when the view route has explicitly returned to form state. */
internal fun shouldShowWinningNumberForm(showForm: Boolean, resultView: String): Boolean =
    showForm && resultView.isBlank()
