package io.github.tuantha8203.ecommerce.app.catalog.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import io.github.tuantha8203.ecommerce.app.catalog.ProductSummary;
import java.util.List;
import java.util.Map;
import java.util.stream.LongStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;

/**
 * Kiểm adapter HTTP mà không cần catalog-service chạy thật: MockRestServiceServer chặn request ngay trong RestClient.
 * (P41 dùng WireMock: một HTTP server thật, giả được cả độ trễ để thử timeout.)
 */
@DisplayName("HttpProductLookup: monolith gọi catalog-service (P40)")
class HttpProductLookupTest {

    private static final String SUMMARIES_URL = "http://catalog/api/v1/products/summaries";

    private final RestClient.Builder builder = RestClient.builder().baseUrl("http://catalog");
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final HttpProductLookup lookup = new HttpProductLookup(builder.build());

    @Test
    @DisplayName("Một request cho nhiều id (bỏ id trùng), kết quả gom theo id")
    void findAllByIdSendsOneRequest() {
        server.expect(requestTo(startsWith(SUMMARIES_URL)))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("ids", "1", "2"))
                .andRespond(withSuccess("""
                        [{"id":1,"sku":"SKU-1","name":"Áo thun","price":199000},
                         {"id":2,"sku":"SKU-2","name":"Quần jean","price":250000.50}]
                        """, MediaType.APPLICATION_JSON));

        Map<Long, ProductSummary> found = lookup.findAllById(List.of(1L, 2L, 1L));

        assertThat(found).containsOnlyKeys(1L, 2L);
        assertThat(found.get(1L).name()).isEqualTo("Áo thun");
        assertThat(found.get(2L).price()).isEqualByComparingTo("250000.50");
        server.verify();
    }

    @Test
    @DisplayName("Danh sách rỗng: không gọi mạng")
    void emptyIdsSendNoRequest() {
        assertThat(lookup.findAllById(List.of())).isEmpty();
        server.verify();
    }

    @Test
    @DisplayName("150 id → 2 request (tối đa 100 id mỗi request)")
    void moreThanBatchSizeIsSplit() {
        server.expect(times(2), requestTo(startsWith(SUMMARIES_URL)))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        lookup.findAllById(LongStream.rangeClosed(1, 150).boxed().toList());

        server.verify();
    }

    @Test
    @DisplayName("Id không tồn tại → Optional rỗng (không phải lỗi)")
    void findByIdMissingIsEmpty() {
        server.expect(requestTo(startsWith(SUMMARIES_URL)))
                .andExpect(queryParam("ids", "999"))
                .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThat(lookup.findById(999L)).isEmpty();
    }

    @Test
    @DisplayName("catalog-service lỗi 5xx → ném lỗi, không nuốt (P41 sẽ biến thành lỗi rõ ràng)")
    void serverErrorPropagates() {
        server.expect(requestTo(startsWith(SUMMARIES_URL))).andRespond(withServerError());

        assertThatThrownBy(() -> lookup.findById(1L)).isInstanceOf(HttpServerErrorException.class);
    }
}
