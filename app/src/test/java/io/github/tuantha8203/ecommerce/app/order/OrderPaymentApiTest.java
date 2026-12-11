package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Thanh toán (strategy theo phương thức) và khuyến mãi (strategy theo mã) qua HTTP.
 */
@IntegrationTest
@DisplayName("Thanh toán và khuyến mãi qua API")
class OrderPaymentApiTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    JdbcClient jdbc;

    String email;
    Long productId; // 100.000, không quản lý kho

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        email = "pay-" + suffix + "@example.com";
        CategoryDocument category = categories.findBySlug("ao").orElseThrow();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "PAY-" + suffix.toUpperCase(),
                        "Hang pay",
                        null,
                        new BigDecimal("100000"),
                        CategoryRef.of(category),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from payments where order_id in (select id from orders where customer_email = :email)")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_items where product_id = :id")
                .param("id", productId)
                .update();
        jdbc.sql("delete from orders where customer_email = :email")
                .param("email", email)
                .update();
        jdbc.sql("delete from order_audit_log where customer_email = :email")
                .param("email", email)
                .update();
        products.deleteById(productId);
    }

    @Test
    @DisplayName("danh sách phương thức lấy từ các strategy đang có")
    void listsPaymentMethods() throws Exception {
        mockMvc.perform(get("/api/v1/payment-methods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItems("COD", "FAKE_CARD")));
    }

    @Test
    @DisplayName("thẻ tok_ok: CAPTURED, đơn PAID, lưu 1 lần thanh toán đúng số tiền")
    void cardPaymentCapturesAndMarksPaid() throws Exception {
        Long id = createOrder(3, null);

        pay(id, "FAKE_CARD", "tok_ok")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("PAID"))
                .andExpect(jsonPath("$.payment.status").value("CAPTURED"))
                .andExpect(jsonPath("$.payment.method").value("FAKE_CARD"));

        assertThat(paymentsOf(id)).singleElement().satisfies(row -> {
            assertThat(row).containsEntry("status", "CAPTURED");
            assertThat((BigDecimal) row.get("amount")).isEqualByComparingTo("300000");
        });
    }

    @Test
    @DisplayName("COD: đơn PAID, thanh toán PENDING_COLLECTION (thu khi giao)")
    void cashOnDeliveryIsPendingCollection() throws Exception {
        Long id = createOrder(1, null);

        pay(id, "COD", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("PAID"))
                .andExpect(jsonPath("$.payment.status").value("PENDING_COLLECTION"));
    }

    @Test
    @DisplayName("thẻ bị từ chối: 402, đơn vẫn PENDING, lần thử DECLINED vẫn được lưu; thử lại thẻ khác thì được")
    void declinedCardKeepsOrderPendingButRecordsAttempt() throws Exception {
        Long id = createOrder(1, null);

        pay(id, "FAKE_CARD", "tok_declined")
                .andExpect(status().is(402))
                .andExpect(jsonPath("$.title").value("Thanh toán bị từ chối"))
                .andExpect(jsonPath("$.paymentId").isNumber());
        mockMvc.perform(get("/api/v1/orders/{id}", id))
                .andExpect(jsonPath("$.status").value("PENDING"));
        assertThat(paymentsOf(id)).extracting(row -> row.get("status")).containsExactly("DECLINED");

        pay(id, "FAKE_CARD", "tok_ok").andExpect(status().isOk());
        assertThat(paymentsOf(id)).extracting(row -> row.get("status")).containsExactly("DECLINED", "CAPTURED");
    }

    @Test
    @DisplayName("phương thức không hỗ trợ: 422, không có lần thanh toán nào")
    void unknownMethodIsRejected() throws Exception {
        Long id = createOrder(1, null);

        pay(id, "BITCOIN", null)
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.title").value("Phương thức thanh toán không hợp lệ"));

        assertThat(paymentsOf(id)).isEmpty();
    }

    @Test
    @DisplayName("đơn đã thanh toán: thanh toán lần nữa → 409 và KHÔNG thu tiền lần hai")
    void paidOrderIsNeverChargedTwice() throws Exception {
        Long id = createOrder(1, null);
        pay(id, "FAKE_CARD", "tok_ok").andExpect(status().isOk());

        pay(id, "FAKE_CARD", "tok_ok").andExpect(status().isConflict());

        assertThat(paymentsOf(id)).hasSize(1);
    }

    @Test
    @DisplayName("SALE10: đơn 300.000 giảm 30.000, thẻ bị trừ đúng 270.000")
    void promotionDiscountIsWhatGetsCharged() throws Exception {
        String body = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(3, "sale10")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subtotal").value(300000))
                .andExpect(jsonPath("$.discount").value(30000))
                .andExpect(jsonPath("$.total").value(270000))
                .andExpect(jsonPath("$.promoCode").value("SALE10"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        Long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        pay(id, "FAKE_CARD", "tok_ok").andExpect(status().isOk());

        assertThat((BigDecimal) paymentsOf(id).getFirst().get("amount")).isEqualByComparingTo("270000");
    }

    @Test
    @DisplayName("mã không tồn tại hoặc đơn không đủ điều kiện: 422, không tạo đơn")
    void invalidPromotionsAreRejected() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(1, "KHONGCO")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.title").value("Mã khuyến mãi không hợp lệ"));
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(2, "GIAM50K")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.title").value("Vi phạm quy tắc nghiệp vụ"));

        assertThat(jdbc.sql("select count(*) from orders where customer_email = :email")
                        .param("email", email)
                        .query(Long.class)
                        .single())
                .isZero();
    }

    private Long createOrder(int quantity, String promoCode) throws Exception {
        String body = mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orderJson(quantity, promoCode)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String orderJson(int quantity, String promoCode) {
        String promo = promoCode == null ? "" : ",\"promoCode\":\"%s\"".formatted(promoCode);
        return "{\"customerEmail\":\"%s\",\"items\":[{\"productId\":%d,\"quantity\":%d}]%s}"
                .formatted(email, productId, quantity, promo);
    }

    private ResultActions pay(Long orderId, String method, String token) throws Exception {
        String tokenJson = token == null ? "" : ",\"token\":\"%s\"".formatted(token);
        return mockMvc.perform(post("/api/v1/orders/{id}/payments", orderId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"method\":\"%s\"%s}".formatted(method, tokenJson)));
    }

    private List<Map<String, Object>> paymentsOf(Long orderId) {
        return jdbc.sql("select status, amount from payments where order_id = :id order by id")
                .param("id", orderId)
                .query()
                .listOfRows();
    }
}
