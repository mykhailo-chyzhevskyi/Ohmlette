package ua.chyzhevskyi.ohmlette.datasheets

import org.junit.Assert.*
import org.junit.Test
import java.io.FileNotFoundException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AnalysisMessagesTest {
    private val sensitiveDetail="internal-host.example /private/document.pdf token=DO_NOT_DISPLAY"

    private fun assertSanitized(message:String) {
        assertFalse(message.contains("DO_NOT_DISPLAY"))
        assertFalse(message.contains("internal-host.example"))
        assertFalse(message.contains("/private/document.pdf"))
    }

    @Test fun authRouteAndServerErrorsKeepTheirRecoveryWhenDetailMentionsPdf() {
        assertTrue(analysisHttpMessage(403,sensitiveDetail).contains("відхилив доступ"))
        assertTrue(analysisHttpMessage(401,"encrypted PDF $sensitiveDetail").contains("відхилив доступ"))
        assertTrue(analysisHttpMessage(404,sensitiveDetail).contains("адресою немає сервісу"))
        assertTrue(analysisHttpMessage(500,sensitiveDetail).contains("На сервері сталася помилка"))
        for(code in listOf(401,403,404,500)) assertSanitized(analysisHttpMessage(code,sensitiveDetail))
    }

    @Test fun endpointSaveValidationRejectsCredentialsParametersAndMalformedAddresses() {
        for(address in listOf("", "garbage", "ftp://server.test", "https://user:DO_NOT_DISPLAY@server.test", "https://server.test?token=DO_NOT_DISPLAY", "https://server.test#fragment", "http://server.test:70000")) {
            val issue=analysisEndpointIssue(address)
            assertNotNull("Invalid address must not enable Save: $address",issue)
            assertSanitized(issue!!)
            assertNotNull(analysisInputIssue(address,"PART",false,"",true))
        }
        for(address in listOf("http://10.0.2.2:8000", "https://server.test/api", " https://server.test/ ")) {
            assertNull("Valid development/HTTPS endpoint must stay usable",analysisEndpointIssue(address))
        }
    }

    @Test fun timeoutExplainsUncertainCompletionBeforeRetry() {
        val message=analysisErrorMessage(SocketTimeoutException(sensitiveDetail))
        assertTrue(message.contains("міг завершитися"))
        assertTrue(message.contains("перевірте картки перед повтором"))
        assertSanitized(message)
    }

    @Test fun unavailableNetworkSuggestsCheckingConnectionInsteadOfReplacingPdf() {
        for(error in listOf(UnknownHostException(sensitiveDetail),ConnectException(sensitiveDetail))) {
            val message=analysisErrorMessage(error)
            assertTrue(message.contains("мережу"))
            assertTrue(message.contains("адресу"))
            assertFalse(message.contains("Оберіть файл"))
            assertSanitized(message)
        }
    }

    @Test fun quotaIsDistinguishedFromProviderConfigurationFailure() {
        val quota=analysisHttpMessage(503,"RESOURCE_EXHAUSTED $sensitiveDetail")
        val provider=analysisHttpMessage(503,"Provider credentials rejected: $sensitiveDetail")
        assertTrue(quota.contains("Ліміт"))
        assertTrue(quota.contains("Зачекайте"))
        assertTrue(provider.contains("провайдера"))
        assertNotEquals(quota,provider)
        assertSanitized(quota)
        assertSanitized(provider)
        assertTrue(analysisHttpMessage(429,"").contains("Ліміт"))
    }

    @Test fun pdfRestrictionsOfferDifferentRecoveryActions() {
        assertTrue(analysisHttpMessage(413,"").contains("15 МіБ"))
        assertTrue(analysisHttpMessage(400,"Захищені паролем PDF").contains("незахищену копію"))
        assertTrue(analysisHttpMessage(400,"Не знайдено текстового шару").contains("текстовий даташит"))
        assertTrue(analysisHttpMessage(400,"Підтримуються PDF до 100 сторінок").contains("до 100 сторінок"))
        assertTrue(analysisHttpMessage(422,sensitiveDetail).contains("збережений текстовий PDF"))
        assertSanitized(analysisHttpMessage(422,sensitiveDetail))
    }

    @Test fun lostFilePermissionAsksToSelectFileAgainWithoutExposingPath() {
        for(error in listOf(SecurityException(sensitiveDetail),FileNotFoundException(sensitiveDetail))) {
            val message=analysisErrorMessage(error)
            assertTrue(message.contains("Доступ"))
            assertTrue(message.contains("Оберіть файл повторно"))
            assertSanitized(message)
        }
    }

    @Test fun untrustedServerTextNeverAppearsInHttpMessages() {
        for(code in listOf(400,401,403,404,422,429,500,503)) {
            val message=analysisHttpMessage(code,sensitiveDetail)
            assertTrue(message.isNotBlank())
            assertSanitized(message)
        }
        assertTrue(analysisHttpMessage(400,"Некоректний артикул").contains("суфіксом"))
    }

    @Test fun interruptedConnectionAndUnexpectedFailurePreserveUsefulRecovery() {
        val interrupted=analysisErrorMessage(IOException(sensitiveDetail))
        assertTrue(interrupted.contains("З’єднання перервано"))
        val unexpected=analysisErrorMessage(IllegalStateException(sensitiveDetail))
        assertTrue(unexpected.contains("введені дані збережені"))
        assertSanitized(interrupted)
        assertSanitized(unexpected)
    }

    @Test fun locallyAuthoredPdfErrorKeepsItsActionableExplanation() {
        val explanation="Вибраний PDF порожній. Оберіть інший файл."
        assertEquals(explanation,analysisErrorMessage(AnalysisUiException(explanation)))
    }
}
