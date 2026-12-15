package app.vouch

import app.vouch.data.Category
import app.vouch.feature.proof.Label
import app.vouch.feature.proof.ProofRules
import app.vouch.feature.proof.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ProofRulesTest {

    private fun labels(vararg pairs: Pair<String, Float>) = pairs.map { Label(it.first, it.second) }

    @Test fun bookCountsForReading() {
        val v = ProofRules.judge(Category.Read, labels("book jacket" to 0.55f, "envelope" to 0.1f))
        assertTrue(v is Verdict.Matches)
        assertEquals("book jacket", (v as Verdict.Matches).seen)
    }

    @Test fun dumbbellCountsForGym() {
        assertTrue(ProofRules.judge(Category.Gym, labels("dumbbell" to 0.4f)) is Verdict.Matches)
    }

    @Test fun plateOfFoodCountsForMeal() {
        assertTrue(ProofRules.judge(Category.Meal, labels("plate" to 0.2f, "hot pot" to 0.1f)) is Verdict.Matches)
    }

    @Test fun photoOfAMonitorIsRejected() {
        val v = ProofRules.judge(Category.Gym, labels("monitor" to 0.3f, "screen" to 0.2f, "dumbbell" to 0.1f))
        assertTrue(v is Verdict.Screen)
    }

    @Test fun screenshotOfAWebsiteIsRejected() {
        assertTrue(ProofRules.judge(Category.Meal, labels("web site" to 0.6f, "plate" to 0.1f)) is Verdict.Screen)
    }

    @Test fun eReaderIsFineForReading() {
        assertTrue(ProofRules.judge(Category.Read, labels("hand-held computer" to 0.5f, "book jacket" to 0.15f)) is Verdict.Matches)
    }

    @Test fun unrelatedPhotoIsUnsure() {
        val v = ProofRules.judge(Category.Gym, labels("pizza" to 0.7f))
        assertTrue(v is Verdict.Unsure)
        assertEquals("pizza", (v as Verdict.Unsure).seen)
    }

    @Test fun weakMatchIsUnsure() {
        assertTrue(ProofRules.judge(Category.Read, labels("cup" to 0.5f, "book jacket" to 0.04f)) is Verdict.Unsure)
    }

    @Test fun everyRuleLabelExistsInTheModel() {
        val file = File("src/main/assets/efficientnet_lite2.tflite")
        val names = java.util.zip.ZipFile(file).use { zip ->
            zip.getInputStream(zip.getEntry("labels_without_background.txt")).bufferedReader().readLines().toSet()
        }
        val used = ProofRules.screenLabels + ProofRules.expected.values.flatten()
        val missing = used - names
        assertTrue("Unknown labels: $missing", missing.isEmpty())
    }
}
