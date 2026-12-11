package com.bank.platform.gateway

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.cloud.gateway.route.RouteLocator
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiGatewayApplicationTests {

	@Autowired
	private lateinit var routeLocator: RouteLocator

	@Test
	fun contextLoads() {
	}

	@Test
	fun `routes are loaded from configuration`() {
		val ids = routeLocator.routes.map { it.id }.collectList().block().orEmpty()

		assertEquals(
			setOf("account-service", "transfer-service"),
			ids.toSet(),
			"unexpected routes in gateway configuration: $ids",
		)
		assertTrue(ids.size == 2, "routes should be unique, got: $ids")
	}
}