package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.content.Context;
import android.os.Bundle;
import android.widget.EditText;

import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.core.app.ApplicationProvider;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class SearchControlsTest {
    @Test
    public void unfinishedWordBoundaryAndSelectionSurviveRecreation() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync(this::editAcrossRecreation);
    }

    private void editAcrossRecreation() {
        Context context = ApplicationProvider.getApplicationContext();
        EditText original = new EditText(context);
        original.setText("Joe ");
        original.setSelection(original.length());
        Bundle state = new Bundle();
        SearchControls.saveDraft(original, state);

        EditText restored = new EditText(context);
        SearchControls.restoreDraft(restored, state);
        restored.getText().insert(restored.getSelectionStart(), "Burrow");
        assertEquals("Joe Burrow", restored.getText().toString());

        restored.setSelection(4, 10);
        SearchControls.saveDraft(restored, state);
        SearchControls.restoreDraft(original, state);
        assertEquals(4, original.getSelectionStart());
        assertEquals(10, original.getSelectionEnd());
    }
}
