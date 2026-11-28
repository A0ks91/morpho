package com.morpho.view.adapter

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Test

class InputTypeNamesTest {
    @Test fun capitalizationAndOtherTextFlagsCombine() {
        assertEquals(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
            TextAttributes.parseInputType("textCapWords|textNoSuggestions"),
        )
        assertEquals(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, TextAttributes.parseInputType("textCapSentences"))
        assertEquals(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS, TextAttributes.parseInputType("textPostalAddress"))
        assertEquals(InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_DATE, TextAttributes.parseInputType("date"))
        assertEquals(InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_TIME, TextAttributes.parseInputType("time"))
    }

    @Test fun unknownNamesStillGiveNull() {
        assertEquals(null, TextAttributes.parseInputType("bogus"))
    }
}
