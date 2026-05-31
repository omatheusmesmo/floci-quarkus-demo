package dev.omatheusmesmo;

import io.quarkus.test.junit.QuarkusTest;

import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;

@QuarkusTest
class OrderResourceTest {

    @Test
    void shouldCreateAndRetrieveOrder() {
        given()
                .contentType("application/json")
                .body("{\"id\":\"order-1\",\"customer\":\"matheus\",\"total\":42.0}")
                .when().post("/orders")
                .then()
                .statusCode(201)
                .body("customer", is("matheus"));

        given()
                .when().get("/orders/order-1")
                .then()
                .statusCode(200)
                .body("customer", is("matheus"))
                .body("total", is(42.0f));
    }

    @Test
    void shouldReturn404ForUnknownOrder() {
        given()
                .when().get("/orders/does-not-exist")
                .then()
                .statusCode(404);
    }
}
