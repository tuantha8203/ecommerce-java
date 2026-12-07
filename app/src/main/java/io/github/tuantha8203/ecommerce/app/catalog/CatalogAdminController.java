package io.github.tuantha8203.ecommerce.app.catalog;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/catalog")
@Tag(name = "Catalog admin", description = "Thao tác quản trị catalog (P35 sẽ giới hạn cho ADMIN)")
public class CatalogAdminController {

    private final RatingSummaryService ratingSummaryService;
    private final SearchFieldsService searchFieldsService;

    public CatalogAdminController(RatingSummaryService ratingSummaryService, SearchFieldsService searchFieldsService) {
        this.ratingSummaryService = ratingSummaryService;
        this.searchFieldsService = searchFieldsService;
    }

    @PostMapping("/rating-summaries/rebuild")
    @Operation(summary = "Tính lại điểm đánh giá của mọi sản phẩm từ collection reviews")
    public Map<String, Long> rebuildRatingSummaries() {
        return Map.of("productsWithRating", ratingSummaryService.rebuildAll());
    }

    @PostMapping("/search-fields/rebuild")
    @Operation(summary = "Tính lại trường tìm kiếm đã chuẩn hoá (search.name, search.description) cho mọi sản phẩm")
    public Map<String, Long> rebuildSearchFields() {
        return Map.of("modified", searchFieldsService.rebuildAll());
    }
}