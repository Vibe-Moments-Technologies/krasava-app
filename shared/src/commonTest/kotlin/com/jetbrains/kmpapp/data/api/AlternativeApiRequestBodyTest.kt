package com.jetbrains.kmpapp.data.api

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Регрессия: общий Ktor Json с encodeDefaults=false молча выбрасывал
 * p_organization_id, RPC отвечал 404, приложение показывало E-999 и пусто.
 */
class AlternativeApiRequestBodyTest {

    @Test
    fun freeRoomsRequestAlwaysContainsOrganizationId() {
        val body = buildFreeRoomsRequestBody(
            organizationId = "mirea",
            fromIso = "2026-12-06T09:00:00+03:00",
            toIso = "2026-12-06T10:30:00+03:00"
        )
        assertTrue("\"p_organization_id\":\"mirea\"" in body, "body=$body")
        assertTrue("\"p_from\":\"2026-12-06T09:00:00+03:00\"" in body, "body=$body")
        assertTrue("\"p_to\":\"2026-12-06T10:30:00+03:00\"" in body, "body=$body")
    }
}
