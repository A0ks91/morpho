package com.morpho.runtime

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri

/**
 * Runs [MorphoUpdate.startup] before `Application.onCreate` and before any Activity inflates, so a
 * staged update is the generation the first frame is built from instead of appearing after it.
 *
 * A ContentProvider is created earlier than Application.onCreate and earlier than any Activity, which
 * is exactly the moment the guarantee needs, and it costs the library no dependency. The work itself
 * is a read of the update state plus a register, because [MorphoUpdate.stage] already verified,
 * opened and linked the module. When no [MorphoUpdate.Config] is registered (through
 * [MorphoUpdate.configure] or [MorphoUpdate.bootstrap]) this does nothing.
 */
public class MorphoActivationProvider : ContentProvider() {
    override fun onCreate(): Boolean {
        val app = context ?: return false
        MorphoUpdate.startup(app)
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = null

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
