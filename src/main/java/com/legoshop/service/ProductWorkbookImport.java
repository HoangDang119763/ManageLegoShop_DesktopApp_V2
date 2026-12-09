package com.legoshop.service;

import com.legoshop.dto.BUSResult;
import com.legoshop.dto.ProductDTO;
import com.legoshop.enums.BUSOperationResult;
import com.legoshop.util.AppMessages;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ProductWorkbookImport {
    static final List<String> HEADERS = List.of("Tên sản phẩm", "Tên thể loại", "Giá bán", "Mô tả");

    private ProductWorkbookImport() {}

    public static void writeTemplate(File file) throws IOException {
        ExcelService.getInstance().<String>exportRows(file.getPath(), HEADERS, sink -> {},
                (row, item) -> {}, true);
    }

    static ArrayList<ProductDTO> read(File file, java.util.Map<String, Integer> categoryIds) throws IOException {
        var formatter = new DataFormatter(Locale.ROOT);
        var products = new ArrayList<ProductDTO>();
        try (var book = WorkbookFactory.create(file)) {
            if (book.getNumberOfSheets() == 0 || book.getSheetAt(0).getRow(0) == null) {
                throw new IllegalArgumentException(AppMessages.text("product.import.invalid-header"));
            }
            var sheet = book.getSheetAt(0);
            var header = sheet.getRow(0);
            for (int i = 0; i < HEADERS.size(); i++) {
                if (!HEADERS.get(i).equals(formatter.formatCellValue(header.getCell(i)).trim())) {
                    throw new IllegalArgumentException(AppMessages.text("product.import.invalid-header"));
                }
            }
            for (var row : sheet) {
                if (row.getRowNum() == 0) continue;
                var fields = new ArrayList<String>();
                for (int i = 0; i < HEADERS.size(); i++) {
                    fields.add(formatter.formatCellValue(row.getCell(i)).trim());
                }
                if (fields.stream().allMatch(String::isBlank)) continue;
                try {
                    var product = new ProductDTO();
                    product.setName(fields.get(0));
                    String category = fields.get(1);
                    if (!category.isEmpty() && !com.legoshop.validation.ValidationUtils.getInstance()
                            .validateVietnameseText100(category)) {
                        throw new IllegalArgumentException();
                    }
                    product.setCategoryId(categoryIds.getOrDefault(categoryKey(category), 1));
                    product.setSellingPrice(new BigDecimal(fields.get(2)));
                    product.setDescription(fields.get(3).isBlank() ? null : fields.get(3));
                    if (!ProductService.getInstance().isValidProductInputForExcel(product)) {
                        throw new IllegalArgumentException();
                    }
                    products.add(product);
                } catch (IllegalArgumentException invalid) {
                    throw new IllegalArgumentException(AppMessages.text("product.import.invalid-row")
                            .formatted(row.getRowNum() + 1), invalid);
                }
            }
        }
        return products;
    }

    static String categoryKey(String name) {
        return name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public static BUSResult importFile(File file) {
        try {
            var categories = new java.util.HashMap<String, Integer>();
            for (var category : CategoryService.getInstance().getAll()) {
                categories.merge(categoryKey(category.getName()), category.getId(), Math::min);
            }
            var rows = read(file, categories);
            int result = ProductService.getInstance().insertListProductExcel(rows);
            return switch (result) {
                case 1 -> new BUSResult(BUSOperationResult.SUCCESS,
                        AppMessages.text("product.import.success").formatted(rows.size()));
                case 2 -> new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.text("product.import.empty"));
                case 4 -> new BUSResult(BUSOperationResult.INVALID_DATA, AppMessages.PRODUCT_ADD_CATEGORY_INVALID);
                default -> new BUSResult(BUSOperationResult.FAIL, AppMessages.text("product.import.failed"));
            };
        } catch (IllegalArgumentException invalid) {
            return new BUSResult(BUSOperationResult.INVALID_DATA, invalid.getMessage());
        } catch (IOException error) {
            return new BUSResult(BUSOperationResult.FAIL, AppMessages.text("product.import.failed"));
        }
    }
}
