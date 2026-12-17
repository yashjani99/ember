package ca.yashjani.ember.domain.logs

import ca.yashjani.ember.data.settings.GlucoseUnit
import ca.yashjani.ember.data.settings.WeightUnit
import java.util.Locale
import kotlin.math.roundToInt

/** Unit conversions. Values are always stored as kg and mmol/L; conversion happens only for display and input. */
object Units {
    const val LB_PER_KG = 2.2046226218

    /** mg/dL ÷ 18.016 = mmol/L (plan §12). */
    const val MGDL_PER_MMOL = 18.016

    fun kgToLb(kg: Double) = kg * LB_PER_KG

    fun lbToKg(lb: Double) = lb / LB_PER_KG

    fun mmolToMgdl(mmol: Double) = mmol * MGDL_PER_MMOL

    fun mgdlToMmol(mgdl: Double) = mgdl / MGDL_PER_MMOL

    fun weightFromKg(kg: Double, unit: WeightUnit) = if (unit == WeightUnit.KG) kg else kgToLb(kg)

    fun weightToKg(value: Double, unit: WeightUnit) = if (unit == WeightUnit.KG) value else lbToKg(value)

    fun glucoseFromMmol(mmol: Double, unit: GlucoseUnit) = if (unit == GlucoseUnit.MMOL_L) mmol else mmolToMgdl(mmol)

    fun glucoseToMmol(value: Double, unit: GlucoseUnit) = if (unit == GlucoseUnit.MMOL_L) value else mgdlToMmol(value)

    fun formatWeight(kg: Double, unit: WeightUnit): String =
        String.format(Locale.getDefault(), "%.1f %s", weightFromKg(kg, unit), if (unit == WeightUnit.KG) "kg" else "lb")

    fun formatGlucose(mmol: Double, unit: GlucoseUnit): String = if (unit == GlucoseUnit.MMOL_L) {
        String.format(Locale.getDefault(), "%.1f mmol/L", mmol)
    } else {
        "${mmolToMgdl(mmol).roundToInt()} mg/dL"
    }

    /** BMI = kg / m². Informational only — the app never labels or judges it. */
    fun bmi(kg: Double, heightCm: Double): Double {
        val m = heightCm / 100
        return kg / (m * m)
    }
}
