package io.github.tuantha8203.ecommerce.app.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.TestJwts;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import io.github.tuantha8203.ecommerce.app.order.adapter.in.web.OrderController;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Hai khách (alice, bob) với token THẬT (JWT, email trong token), trên MockMvc KHÔNG có user mặc định.
 * Mỗi lần chạy một cặp email mới (p37-…): test không đụng dữ liệu của nhau, dọn bằng tiền tố.
 */
@IntegrationTest
@DisplayName("Đơn hàng: chỉ chủ đơn hoặc ADMIN được đụng vào (chống IDOR)")
class OrderOwnershipTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    OrderController controller;

    MockMvc mvc;
    Long productId;
    String alice;
    String aliceEmail;
    String bob;
    String bobEmail;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        alice = TestJwts.token("p37-alice-" + suffix, "CUSTOMER").build();
        aliceEmail = "p37-alice-" + suffix + "@ecommerce.local";
        bob = TestJwts.token("p37-bob-" + suffix, "CUSTOMER").build();
        bobEmail = "p37-bob-" + suffix + "@ecommerce.local";
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "P37-" + suffix.toUpperCase(),
                        "Ao P37",
                        null,
                        new BigDecimal("150000"),
                        CategoryRef.of(categories.findBySlug("ao").orElseThrow()),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from order_items where order_id in (select id from orders where customer_email like 'p37-%')")
                .update();
        jdbc.sql("delete from orders where customer_email like 'p37-%'").update();
        products.deleteById(productId);
    }

    @Test
    @DisplayName("customer đặt đơn KHÔNG gửi email: đơn thuộc về email trong token")
    void customerPlacesOrderForThemselves() throws Exception {
        place(alice, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerEmail").value(aliceEmail));
    }

    @Test
    @DisplayName("customer gửi email người khác trong body: 403, không có đơn nào được tạo")
    void customerCannotPlaceOrderForSomeoneElse() throws Exception {
        place(alice, bobEmail)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.title").value("Không có quyền"));

        assertThat(countOrders(bobEmail)).isZero();
    }

    @Test
    @DisplayName("chủ đơn xem được đơn của mình")
    void ownerCanReadOrder() throws Exception {
        Long id = placeAndGetId(alice);

        mvc.perform(get("/api/v1/orders/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerEmail").value(aliceEmail));
    }

    @Test
    @DisplayName("IDOR: customer khác xem đơn bằng cách đổi id trên URL → 403")
    void anotherCustomerCannotReadOrder() throws Exception {
        Long id = placeAndGetId(alice);

        mvc.perform(get("/api/v1/orders/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Đơn hàng #" + id + " không thuộc về bạn"));
    }

    @Test
    @DisplayName("customer khác huỷ đơn → 403 và đơn vẫn PENDING; chủ đơn huỷ được")
    void onlyOwnerCanCancel() throws Exception {
        Long id = placeAndGetId(alice);

        mvc.perform(post("/api/v1/orders/{id}/cancel", id).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(status().isForbidden());
        assertThat(orderStatus(id)).isEqualTo("PENDING");

        mvc.perform(post("/api/v1/orders/{id}/cancel", id).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk());
        assertThat(orderStatus(id)).isEqualTo("CANCELLED");
    }

    @Test
    @DisplayName("customer khác thanh toán đơn → 403, cổng thanh toán KHÔNG được gọi")
    void anotherCustomerCannotPay() throws Exception {
        Long id = placeAndGetId(alice);

        mvc.perform(post("/api/v1/orders/{id}/payments", id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"method\":\"COD\"}"))
                .andExpect(status().isForbidden());

        assertThat(jdbc.sql("select count(*) from payments where order_id = :id")
                        .param("id", id)
                        .query(Long.class)
                        .single())
                .isZero();
        assertThat(orderStatus(id)).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("danh sách: chỉ đơn của mình; hỏi danh sách của người khác → 403")
    void customerListsOnlyOwnOrders() throws Exception {
        placeAndGetId(alice);
        placeAndGetId(bob);

        mvc.perform(get("/api/v1/orders").header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].customerEmail").value(aliceEmail));
        mvc.perform(get("/api/v1/orders")
                        .param("customerEmail", bobEmail)
                        .header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN xem được đơn và danh sách của bất kỳ khách nào")
    void adminCanSeeAnyOrder() throws Exception {
        Long id = placeAndGetId(alice);
        String admin = TestJwts.admin();

        mvc.perform(get("/api/v1/orders/{id}", id).header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/orders")
                        .param("customerEmail", aliceEmail)
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("ADMIN đặt hộ khách (tổng đài): đơn thuộc về email được chỉ định")
    void adminPlacesOrderOnBehalfOfCustomer() throws Exception {
        place(TestJwts.admin(), aliceEmail)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.customerEmail").value(aliceEmail));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    @DisplayName("lớp 2: @PreAuthorize chặn customer gọi ship, kể cả khi đi vòng qua luật URL")
    void methodSecurityGuardsAdminActions() {
        assertThatThrownBy(() -> controller.ship(999_999L)).isInstanceOf(AccessDeniedException.class);
    }

    // ---------------------------------------------------------------- tiện ích

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private ResultActions place(String token, String customerEmail) throws Exception {
        String emailField = customerEmail == null ? "" : "\"customerEmail\":\"%s\",".formatted(customerEmail);
        return mvc.perform(post("/api/v1/orders")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{%s\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(emailField, productId)));
    }

    private Long placeAndGetId(String token) throws Exception {
        String body = place(token, null)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long countOrders(String email) {
        return jdbc.sql("select count(*) from orders where customer_email = :email")
                .param("email", email)
                .query(Long.class)
                .single();
    }

    private String orderStatus(Long orderId) {
        return jdbc.sql("select status from orders where id = :id")
                .param("id", orderId)
                .query(String.class)
                .single();
    }
}
