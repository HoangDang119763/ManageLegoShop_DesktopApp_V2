package com.legoshop.service;

import com.legoshop.repository.EmployeeRepository;
import com.legoshop.repository.EmploymentHistoryRepository;
import com.legoshop.repository.LeaveRequestRepository;
import com.legoshop.repository.PayrollHistoryRepository;
import com.legoshop.repository.TimeSheetRepository;
import com.legoshop.dto.AllowanceDTO;
import com.legoshop.dto.DepartmentDTO;
import com.legoshop.dto.EmployeeDTO;
import com.legoshop.dto.FineDTO;
import com.legoshop.dto.HrStatisticDTO;
import com.legoshop.dto.HrStatisticDTO.DepartmentDistributionItem;
import com.legoshop.dto.HrStatisticDTO.FineRewardRow;
import com.legoshop.dto.HrStatisticDTO.HeadcountPoint;
import com.legoshop.dto.HrStatisticDTO.RewardFineSummary;
import com.legoshop.dto.HrStatisticDTO.StatusDistributionItem;
import com.legoshop.dto.PositionDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class HrStatisticService {

        private static final HrStatisticService INSTANCE = new HrStatisticService();
        private static final int MEAL_ALLOWANCE_ID = 1;
        private static final int ACCOMMODATION_ALLOWANCE_ID = 2;
        private static final int TRANSPORT_ALLOWANCE_ID = 3;

        private HrStatisticService() {
        }

        public static HrStatisticService getInstance() {
                return INSTANCE;
        }

        public HrStatisticDTO getHrStatistic(int month, int year) {
                if (month < 1 || month > 12) {
                        throw new IllegalArgumentException("Tháng không hợp lệ (1-12).");
                }
                int currentYear = LocalDate.now().getYear();
                if (year < 2000 || year > currentYear) {
                        throw new IllegalArgumentException("Năm thống kê không hợp lệ.");
                }

                int totalEmployees = EmployeeRepository.getInstance().countActiveEmployees();
                int newEmployees = EmployeeRepository.getInstance().countNewEmployeesInMonth(month, year);
                BigDecimal totalPaidSalary = PayrollHistoryRepository.getInstance().sumNetSalaryByMonthYear(month, year);
                List<HeadcountPoint> headcountOverTime = EmploymentHistoryRepository.getInstance().getHeadcountOverTime(month,
                                year);
                List<StatusDistributionItem> statusDistribution = EmployeeRepository.getInstance().getStatusDistribution();
                List<DepartmentDistributionItem> departmentDistribution = EmployeeRepository.getInstance()
                                .getDepartmentDistribution();

                HrStatisticDTO dto = new HrStatisticDTO();
                dto.setTotalEmployees(totalEmployees);
                dto.setNewEmployees(newEmployees);
                dto.setTotalPaidSalary(totalPaidSalary);
                dto.setHeadcountOverTime(headcountOverTime);
                dto.setHeadcountChanges(EmploymentHistoryRepository.getInstance().getHeadcountChanges(month, year));
                dto.setStatusDistribution(statusDistribution);
                dto.setDepartmentDistribution(departmentDistribution);
                dto.setRewardFineSummary(buildRewardFineSummary(month, year));
                dto.setFineRewardRows(buildFineRewardRows(month, year));

                // Chấm công
                dto.setAttendanceStat(TimeSheetRepository.getInstance().getAttendanceStat(month, year));
                dto.setAttendanceRows(TimeSheetRepository.getInstance().getAttendanceRows(month, year));
                dto.setDailyWorkPoints(TimeSheetRepository.getInstance().getDailyWorkPoints(month, year));

                // Nghỉ phép
                dto.setLeaveStat(LeaveRequestRepository.getInstance().getLeaveStat(month, year));
                dto.setLeaveByType(LeaveRequestRepository.getInstance().getLeaveByType(month, year));
                dto.setLeaveByStatus(LeaveRequestRepository.getInstance().getLeaveByStatus(month, year));
                dto.setLeaveRows(LeaveRequestRepository.getInstance().getLeaveRows(month, year));

                // Thống kê lương
                dto.setSalaryStat(PayrollHistoryRepository.getInstance().getSalaryStatForMonth(month, year));
                dto.setSalaryRows(PayrollHistoryRepository.getInstance().getSalaryRows(month, year));

                return dto;
        }

        private RewardFineSummary buildRewardFineSummary(int month, int year) {
                List<FineDTO> finesInMonth = FineService.getInstance().getAll().stream()
                                .filter(f -> f.getCreatedAt() != null
                                                && f.getCreatedAt().getYear() == year
                                                && f.getCreatedAt().getMonthValue() == month)
                                .collect(Collectors.toList());
                Map<Integer, BigDecimal> allowanceAmountById = getAllowanceAmountById();
                List<EmployeeDTO> employees = EmployeeRepository.getInstance().getAll();

                BigDecimal totalAllowance = employees.stream()
                                .map(e -> calculateEmployeeAllowance(e, allowanceAmountById))
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                long employeesWithAllowance = employees.stream()
                                .filter(this::hasAnyAllowanceSupport)
                                .count();

                BigDecimal totalReward = finesInMonth.stream()
                                .filter(f -> "REWARD".equalsIgnoreCase(f.getType()))
                                .map(f -> safeAmount(f.getAmount()).abs())
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                long employeesWithReward = finesInMonth.stream()
                                .filter(f -> "REWARD".equalsIgnoreCase(f.getType()))
                                .map(FineDTO::getEmployeeId)
                                .distinct()
                                .count();

                BigDecimal totalFine = finesInMonth.stream()
                                .filter(f -> "DISCIPLINE".equalsIgnoreCase(f.getType()))
                                .map(f -> safeAmount(f.getAmount()).abs())
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
                long employeesWithFine = finesInMonth.stream()
                                .filter(f -> "DISCIPLINE".equalsIgnoreCase(f.getType()))
                                .map(FineDTO::getEmployeeId)
                                .distinct()
                                .count();

                RewardFineSummary summary = new RewardFineSummary();
                summary.setTotalAllowance(totalAllowance);
                summary.setEmployeesWithAllowance((int) employeesWithAllowance);
                summary.setTotalReward(totalReward);
                summary.setEmployeesWithReward((int) employeesWithReward);
                summary.setTotalFine(totalFine);
                summary.setEmployeesWithFine((int) employeesWithFine);
                return summary;
        }

        private List<FineRewardRow> buildFineRewardRows(int month, int year) {
                DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

                List<FineDTO> finesInMonth = FineService.getInstance().getAll().stream()
                                .filter(f -> f.getCreatedAt() != null
                                                && f.getCreatedAt().getYear() == year
                                                && f.getCreatedAt().getMonthValue() == month)
                                .collect(Collectors.toList());

                Map<Integer, EmployeeDTO> empMap = EmployeeRepository.getInstance().getAll()
                                .stream().collect(Collectors.toMap(EmployeeDTO::getId, e -> e,
                                                (a, b) -> a));

                Map<Integer, String> deptMap = DepartmentService.getInstance().getAll()
                                .stream().collect(Collectors.toMap(DepartmentDTO::getId, DepartmentDTO::getName,
                                                (a, b) -> a));

                Map<Integer, String> posMap = PositionService.getInstance().getAll()
                                .stream().collect(Collectors.toMap(PositionDTO::getId, PositionDTO::getName,
                                                (a, b) -> a));

                Map<Integer, BigDecimal> allowanceAmountById = getAllowanceAmountById();
                List<FineRewardRow> rows = new ArrayList<>();

                EmployeeRepository.getInstance().getAll().stream()
                                .filter(this::hasAnyAllowanceSupport)
                                .forEach(emp -> {
                                        BigDecimal allowanceAmount = calculateEmployeeAllowance(emp, allowanceAmountById);
                                        if (allowanceAmount.compareTo(BigDecimal.ZERO) <= 0) {
                                                return;
                                        }
                                        rows.add(new FineRewardRow(
                                                        formatEmployeeCode(emp),
                                                        emp.getFullName().trim(),
                                                        emp.getDepartmentId() != null
                                                                        ? deptMap.getOrDefault(emp.getDepartmentId(), "—")
                                                                        : "—",
                                                        emp.getPositionId() != null
                                                                        ? posMap.getOrDefault(emp.getPositionId(), "—")
                                                                        : "—",
                                                        "Phụ cấp",
                                                        "ALLOWANCE",
                                                        allowanceAmount,
                                                        "Hiện tại"));
                                });

                rows.addAll(finesInMonth.stream().map(f -> {
                        EmployeeDTO emp = empMap.get(f.getEmployeeId());
                        String code = emp != null ? formatEmployeeCode(emp) : "—";
                        String name = emp != null
                                        ? emp.getFullName().trim()
                                        : "—";
                        String dept = (emp != null && emp.getDepartmentId() != null)
                                        ? deptMap.getOrDefault(emp.getDepartmentId(), "—")
                                        : "—";
                        String pos = (emp != null && emp.getPositionId() != null)
                                        ? posMap.getOrDefault(emp.getPositionId(), "—")
                                        : "—";
                        String date = f.getCreatedAt() != null
                                        ? f.getCreatedAt().format(fmt)
                                        : "—";
                        String type = f.getType() != null ? f.getType() : "DISCIPLINE";
                        String typeLabel = "REWARD".equalsIgnoreCase(type) ? "Khen thưởng" : "Vi phạm";
                        String level = f.getFineLevel() != null && !f.getFineLevel().isBlank()
                                        ? typeLabel + " - " + f.getFineLevel()
                                        : typeLabel;
                        return new FineRewardRow(code, name, dept, pos,
                                        level,
                                        type.toUpperCase(),
                                        safeAmount(f.getAmount()).abs(), date);
                }).collect(Collectors.toList()));

                return rows;
        }

        private Map<Integer, BigDecimal> getAllowanceAmountById() {
                return AllowanceService.getInstance().getAll().stream()
                                .collect(Collectors.toMap(AllowanceDTO::getId,
                                                a -> safeAmount(a.getAmount()),
                                                (a, b) -> a));
        }

        private boolean hasAnyAllowanceSupport(EmployeeDTO employee) {
                return employee != null && (employee.isMealSupport()
                                || employee.isAccommodationSupport()
                                || employee.isTransportationSupport());
        }

        private BigDecimal calculateEmployeeAllowance(EmployeeDTO employee, Map<Integer, BigDecimal> allowanceAmountById) {
                if (employee == null) {
                        return BigDecimal.ZERO;
                }
                BigDecimal total = BigDecimal.ZERO;
                if (employee.isMealSupport()) {
                        total = total.add(allowanceAmountById.getOrDefault(MEAL_ALLOWANCE_ID, BigDecimal.ZERO));
                }
                if (employee.isAccommodationSupport()) {
                        total = total.add(allowanceAmountById.getOrDefault(ACCOMMODATION_ALLOWANCE_ID, BigDecimal.ZERO));
                }
                if (employee.isTransportationSupport()) {
                        total = total.add(allowanceAmountById.getOrDefault(TRANSPORT_ALLOWANCE_ID, BigDecimal.ZERO));
                }
                return total;
        }

        private BigDecimal safeAmount(BigDecimal value) {
                return value != null ? value : BigDecimal.ZERO;
        }

        private String formatEmployeeCode(EmployeeDTO employee) {
                return employee != null ? String.format("NV%05d", employee.getId()) : "—";
        }
}
