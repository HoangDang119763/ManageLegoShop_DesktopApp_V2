package com.legoshop.service;

import com.legoshop.repository.StatisticRepository;
import com.legoshop.dto.StatisticDTO;
import com.legoshop.dto.StatisticDTO.CategoryRevenue;
import com.legoshop.dto.StatisticDTO.ImportCostPoint;
import com.legoshop.dto.StatisticDTO.ProfitPoint;
import com.legoshop.dto.StatisticDTO.RevenuePoint;
import com.legoshop.dto.StatisticDTO.SalaryPoint;
import com.legoshop.dto.StatisticDTO.SupplierCostItem;
import com.legoshop.enums.Status;
import com.legoshop.enums.StatusType;
import com.legoshop.enums.ViewBy;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

public class StatisticService {
    private static final StatisticService INSTANCE = new StatisticService();

    private StatisticService() {
    }

    public static StatisticService getInstance() {
        return INSTANCE;
    }

    // ===== VALIDATION =====

    private void validateRange(LocalDate from, LocalDate to) {
        if (from == null || to == null)
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ khoảng thời gian.");
        if (from.isAfter(to))
            throw new IllegalArgumentException("Ngày bắt đầu phải trước ngày kết thúc.");
        if (from.isAfter(LocalDate.now()))
            throw new IllegalArgumentException("Ngày bắt đầu không được ở tương lai.");
    }

    // ===== METHOD CHÍNH =====

    /**
     * Tải toàn bộ dữ liệu thống kê doanh thu–doanh số–chi phí–lợi nhuận.
     * Controller gọi phương thức này duy nhất qua TaskUtil.executeAsync.
     */
    public StatisticDTO getAllStatistic(LocalDate from, LocalDate to, ViewBy viewBy) {
        validateRange(from, to);

        ViewBy finalViewBy = (viewBy != null) ? viewBy : ViewBy.MONTH;
        int completedStatusId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.INVOICE, Status.Invoice.COMPLETED)
                .getId();

        // --- Doanh thu ---
        List<RevenuePoint> revenueTimeline = StatisticRepository.getInstance()
                .getRevenueTimeline(from, to, finalViewBy, completedStatusId);
        List<CategoryRevenue> categoryRevenues = StatisticRepository.getInstance()
                .getCategoryRevenue(from, to, completedStatusId);
        List<StatisticDTO.ProductRevenue> productRevenues = StatisticRepository.getInstance()
                .getProductRevenue(from, to);

        BigDecimal totalRevenue = BigDecimal.ZERO;
        int totalInvoiceCount = 0;
        for (RevenuePoint p : revenueTimeline) {
            totalRevenue = totalRevenue.add(p.getRevenue());
            totalInvoiceCount += p.getInvoiceCount();
        }
        BigDecimal avgInvoiceAmount = totalInvoiceCount > 0
                ? totalRevenue.divide(BigDecimal.valueOf(totalInvoiceCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // --- Chi phí nhập hàng ---
        List<ImportCostPoint> importCostTimeline = StatisticRepository.getInstance()
                .getImportCostTimeline(from, to, finalViewBy);
        List<SupplierCostItem> supplierCosts = StatisticRepository.getInstance()
                .getImportCostBySupplier(from, to);

        BigDecimal totalImportCost = BigDecimal.ZERO;
        int totalImportCount = 0;
        for (ImportCostPoint p : importCostTimeline) {
            totalImportCost = totalImportCost.add(p.getCost());
            totalImportCount += p.getImportCount();
        }

        // --- Lương nhân viên ---
        List<SalaryPoint> salaryTimeline = StatisticRepository.getInstance()
                .getSalaryTimelineInRange(from, to);
        BigDecimal totalSalaryCost = salaryTimeline.stream()
                .map(SalaryPoint::getNetSalary)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // --- Lợi nhuận ---
        BigDecimal totalCost = totalImportCost.add(totalSalaryCost);
        BigDecimal profit = totalRevenue.subtract(totalCost);

        List<ProfitPoint> profitTimeline = buildProfitTimeline(from, to, finalViewBy, completedStatusId);

        // --- Build DTO ---
        StatisticDTO dto = new StatisticDTO();
        dto.setRevenueTimeline(revenueTimeline);
        dto.setCategoryRevenues(categoryRevenues);
        dto.setProductRevenues(productRevenues);
        dto.setTotalRevenue(totalRevenue);
        dto.setTotalInvoiceCount(totalInvoiceCount);
        dto.setAvgInvoiceAmount(avgInvoiceAmount);

        dto.setImportCostTimeline(importCostTimeline);
        dto.setSupplierCosts(supplierCosts);
        dto.setTotalImportCost(totalImportCost);
        dto.setTotalImportCount(totalImportCount);

        dto.setSalaryTimeline(salaryTimeline);
        dto.setTotalSalaryCost(totalSalaryCost);

        dto.setTotalCost(totalCost);
        dto.setProfit(profit);
        dto.setProfitTimeline(profitTimeline);

        return dto;
    }

    /**
     * Xây dựng timeline lợi nhuận theo viewBy đang chọn bằng cách gộp:
     * doanh thu, chi nhập hàng, và lương nhân viên cùng granularity.
     */
    private List<ProfitPoint> buildProfitTimeline(LocalDate from, LocalDate to,
                                                   ViewBy viewBy, int completedStatusId) {
        List<RevenuePoint> revByView = StatisticRepository.getInstance()
                .getRevenueTimeline(from, to, viewBy, completedStatusId);
        List<ImportCostPoint> costByView = StatisticRepository.getInstance()
                .getImportCostTimeline(from, to, viewBy);
        List<SalaryPoint> salaryByView = StatisticRepository.getInstance()
                .getSalaryTimelineInRange(from, to, viewBy);

        Map<String, BigDecimal> revMap = revByView.stream()
                .collect(Collectors.toMap(RevenuePoint::getPeriod, RevenuePoint::getRevenue));
        Map<String, BigDecimal> costMap = costByView.stream()
                .collect(Collectors.toMap(ImportCostPoint::getPeriod, ImportCostPoint::getCost));
        Map<String, BigDecimal> salaryMap = salaryByView.stream()
                .collect(Collectors.toMap(SalaryPoint::getPeriod, SalaryPoint::getNetSalary));

        TreeSet<String> allPeriods = new TreeSet<>();
        allPeriods.addAll(revMap.keySet());
        allPeriods.addAll(costMap.keySet());
        allPeriods.addAll(salaryMap.keySet());

        List<ProfitPoint> result = new ArrayList<>();
        for (String period : allPeriods) {
            BigDecimal rev = revMap.getOrDefault(period, BigDecimal.ZERO);
            BigDecimal importCost = costMap.getOrDefault(period, BigDecimal.ZERO);
            BigDecimal salaryCost = salaryMap.getOrDefault(period, BigDecimal.ZERO);
            BigDecimal totalCost = importCost.add(salaryCost);
            BigDecimal profit = rev.subtract(totalCost);
            result.add(new ProfitPoint(period, rev, importCost, salaryCost, totalCost, profit));
        }
        return result;
    }

    // ===== LEGACY (giữ lại để tránh break code cũ) =====

    public ArrayList<StatisticDTO.ProductRevenue> getProductRevenue(LocalDate start, LocalDate end) {
        validateRange(start, end);
        return (ArrayList<StatisticDTO.ProductRevenue>) StatisticRepository.getInstance().getProductRevenue(start, end);
    }

    public ArrayList<StatisticDTO.QuarterlyEmployeeRevenue> getQuarterlyEmployeeRevenue(int year) {
        int currentYear = LocalDate.now().getYear();
        if (year < 2000 || year > currentYear)
            throw new IllegalArgumentException("Năm thống kê không hợp lệ.");
        return (ArrayList<StatisticDTO.QuarterlyEmployeeRevenue>) StatisticRepository.getInstance()
                .getQuarterlyEmployeeRevenue(year);
    }

    public StatisticDTO getRevenueStatistic(LocalDate from, LocalDate to, ViewBy viewBy) {
        validateRange(from, to);
        ViewBy finalViewBy = (viewBy != null) ? viewBy : ViewBy.DAY;
        int completedStatusId = StatusService.getInstance()
                .getByTypeAndStatusName(StatusType.INVOICE, Status.Invoice.COMPLETED)
                .getId();
        List<RevenuePoint> timeline = StatisticRepository.getInstance()
                .getRevenueTimeline(from, to, finalViewBy, completedStatusId);
        List<CategoryRevenue> categoryRevenues = StatisticRepository.getInstance()
                .getCategoryRevenue(from, to, completedStatusId);

        BigDecimal totalRevenue = BigDecimal.ZERO;
        int totalInvoiceCount = 0;
        for (RevenuePoint point : timeline) {
            totalRevenue = totalRevenue.add(point.getRevenue());
            totalInvoiceCount += point.getInvoiceCount();
        }
        BigDecimal avgInvoiceAmount = totalInvoiceCount > 0
                ? totalRevenue.divide(BigDecimal.valueOf(totalInvoiceCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        StatisticDTO dto = new StatisticDTO();
        dto.setRevenueTimeline(timeline);
        dto.setCategoryRevenues(categoryRevenues);
        dto.setTotalRevenue(totalRevenue);
        dto.setTotalInvoiceCount(totalInvoiceCount);
        dto.setAvgInvoiceAmount(avgInvoiceAmount);
        return dto;
    }
}
