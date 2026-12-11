package io.github.tuantha8203.ecommerce.app.cart;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.tuantha8203.ecommerce.app.IntegrationTest;
import io.github.tuantha8203.ecommerce.app.TestJwts;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryDocumentRepository;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.CategoryRef;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.MongoSequenceGenerator;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocument;
import io.github.tuantha8203.ecommerce.app.catalog.mongo.ProductDocumentRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Chủ giỏ do server quyết định (OWASP A01). MockMvc KHÔNG có user mặc định: ẩn danh là ẩn danh thật.
 */
@IntegrationTest
@DisplayName("Giỏ hàng: chủ giỏ lấy từ token, không từ header")
class CartOwnershipTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    ProductDocumentRepository products;

    @Autowired
    CategoryDocumentRepository categories;

    @Autowired
    MongoSequenceGenerator sequences;

    @Autowired
    StringRedisTemplate redis;

    MockMvc mvc;
    Long productId;
    String aliceName;
    String bobName;
    String guestCartId;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        aliceName = "p38-alice-" + suffix;
        bobName = "p38-bob-" + suffix;
        guestCartId = UUID.randomUUID().toString();
        productId = products.insert(new ProductDocument(
                        sequences.next("products"),
                        "P38-" + suffix.toUpperCase(),
                        "Ao P38",
                        null,
                        new BigDecimal("100000"),
                        CategoryRef.of(categories.findBySlug("ao").orElseThrow()),
                        Map.of(),
                        Instant.now()))
                .id();
    }

    @AfterEach
    void cleanUp() {
        redis.delete(java.util.List.of(userKey(aliceName), userKey(bobName), CartRepository.key("g:" + guestCartId)));
        products.deleteById(productId);
    }

    @Test
    @DisplayName("khách vãng lai: X-Cart-Id phải là UUID v4 (mã dễ đoán bị từ chối)")
    void guestCartIdMustBeRandomUuid() throws Exception {
        mvc.perform(get("/api/v1/cart").header(CartController.GUEST_CART_HEADER, "khach-1"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/cart")
                        .header(CartController.GUEST_CART_HEADER, "00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/cart").header("X-Customer-Id", "customer@ecommerce.local"))
                .andExpect(status().isBadRequest()); // chiêu cũ hết tác dụng
        mvc.perform(get("/api/v1/cart").header(CartController.GUEST_CART_HEADER, guestCartId))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("đã đăng nhập: giỏ theo token, header X-Cart-Id của người khác bị bỏ qua")
    void loggedInCartComesFromTokenNotHeader() throws Exception {
        add(post("/api/v1/cart/items").header(CartController.GUEST_CART_HEADER, guestCartId))
                .andExpect(status().isOk());

        String alice = TestJwts.token(aliceName, "CUSTOMER").build();
        mvc.perform(get("/api/v1/cart")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + alice)
                        .header(CartController.GUEST_CART_HEADER, guestCartId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(0));

        add(post("/api/v1/cart/items").header(HttpHeaders.AUTHORIZATION, "Bearer " + alice))
                .andExpect(status().isOk());
        assertThat(redis.hasKey(userKey(aliceName))).isTrue();
        assertThat(redis.opsForHash().size(CartRepository.key("g:" + guestCartId)))
                .isEqualTo(1); // giỏ khách không bị đụng tới
    }

    @Test
    @DisplayName("hai người dùng không thấy giỏ của nhau")
    void usersCannotSeeEachOthersCart() throws Exception {
        String alice = TestJwts.token(aliceName, "CUSTOMER").build();
        String bob = TestJwts.token(bobName, "CUSTOMER").build();
        add(post("/api/v1/cart/items").header(HttpHeaders.AUTHORIZATION, "Bearer " + alice))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/cart").header(HttpHeaders.AUTHORIZATION, "Bearer " + bob))
                .andExpect(jsonPath("$.items.length()").value(0));
        mvc.perform(get("/api/v1/cart").header(HttpHeaders.AUTHORIZATION, "Bearer " + alice))
                .andExpect(jsonPath("$.items.length()").value(1));
    }

    private ResultActions add(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                .content("{\"productId\":%d,\"quantity\":1}".formatted(productId)));
    }

    /**
     * TestJwts đặt sub = UUID.nameUUIDFromBytes(username), như Keycloak đặt sub là UUID của user.
     */
    private static String userKey(String username) {
        return CartRepository.key("u:" + UUID.nameUUIDFromBytes(username.getBytes()));
    }
}
