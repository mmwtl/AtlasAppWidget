package com.mmwtl.atlasappwidget;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Shared dialog for editing the custom GInputBridge fuel formula. */
final class FuelFormulaDialog {
    private FuelFormulaDialog() {
    }

    static void show(Context context, Prefs prefs, Runnable onSaved) {
        LinearLayout fields = new LinearLayout(context);
        fields.setOrientation(LinearLayout.VERTICAL);
        fields.setPadding(Ui.dp(context, 24), Ui.dp(context, 8),
                Ui.dp(context, 24), 0);

        TextView explanation = Ui.text(
                context,
                R.string.fuel_formula_dialog_hint,
                14,
                Ui.TEXT_SECONDARY
        );
        explanation.setLineSpacing(0, 1.1f);
        fields.addView(explanation);

        TextView multiplierLabel = Ui.text(
                context, R.string.fuel_multiplier, 14, Ui.TEXT);
        Ui.topMargin(multiplierLabel, 12);
        fields.addView(multiplierLabel);
        EditText multiplier = formulaField(
                context,
                prefs.getFloat(
                        Prefs.KEY_FUEL_MULTIPLIER,
                        FuelLevelProvider.DEFAULT_MULTIPLIER
                )
        );
        fields.addView(multiplier);

        TextView offsetLabel = Ui.text(
                context, R.string.fuel_offset, 14, Ui.TEXT);
        Ui.topMargin(offsetLabel, 12);
        fields.addView(offsetLabel);
        EditText offset = formulaField(
                context,
                prefs.getFloat(
                        Prefs.KEY_FUEL_OFFSET,
                        FuelLevelProvider.DEFAULT_OFFSET
                )
        );
        fields.addView(offset);

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.fuel_formula_dialog_title)
                .setView(fields)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.done, null)
                .create();
        dialog.setOnShowListener(ignored ->
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                    Float parsedMultiplier = parseFormulaValue(context, multiplier);
                    Float parsedOffset = parseFormulaValue(context, offset);
                    if (parsedMultiplier == null || parsedOffset == null) {
                        return;
                    }
                    if (Math.abs(parsedMultiplier) > 100f) {
                        multiplier.setError(context.getString(R.string.fuel_multiplier_range));
                        return;
                    }
                    if (Math.abs(parsedOffset) > 1_000f) {
                        offset.setError(context.getString(R.string.fuel_offset_range));
                        return;
                    }
                    prefs.putFuelFormula(parsedMultiplier, parsedOffset);
                    dialog.dismiss();
                    if (onSaved != null) {
                        onSaved.run();
                    }
                }));
        CompactDialog.show(dialog);
    }

    static String summary(Context context, Prefs prefs) {
        boolean custom = prefs.getBoolean(Prefs.KEY_USE_CUSTOM_FUEL_FORMULA, false);
        float multiplier = prefs.fuelMultiplier();
        float offset = prefs.fuelOffset();
        return context.getString(
                custom
                        ? R.string.fuel_custom_formula_summary
                        : R.string.fuel_default_formula_summary,
                FuelDetailsView.formatNumber(multiplier),
                FuelDetailsView.formatSignedOffset(offset)
        );
    }

    private static EditText formulaField(Context context, float value) {
        EditText field = new EditText(context);
        field.setText(FuelDetailsView.formatNumber(value));
        field.setSelectAllOnFocus(true);
        field.setSingleLine(true);
        field.setTextColor(Ui.TEXT);
        field.setHintTextColor(Ui.TEXT_SECONDARY);
        field.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = Ui.dp(context, 2);
        field.setLayoutParams(params);
        return field;
    }

    private static Float parseFormulaValue(Context context, EditText field) {
        String value = field.getText().toString().trim().replace(',', '.');
        try {
            float parsed = Float.parseFloat(value);
            if (Float.isFinite(parsed)) {
                return parsed;
            }
        } catch (NumberFormatException ignored) {
            // Error is attached to the corresponding field below.
        }
        field.setError(context.getString(R.string.fuel_formula_invalid));
        return null;
    }
}
