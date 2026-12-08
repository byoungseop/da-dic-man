package dadic.common.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.web.server.ResponseStatusException;

import dadic.common.row.ExcelErrorRow;
import dadic.common.service.ExcelHistoryService.Entry;
import dadic.common.service.ExcelRuleService.Checked;

/** 업로드 점검·저장 결과를 화면에 돌려주는 형식. 메뉴마다 같다 */
public final class ExcelUploadResult {

    public record Row(int rowNo, String work, String name, String status, String message) {
    }

    public record Result(String rejected, String fileName, int total, int registered, int changed, int skipped,
            int errors, int noWork, int tempSaved, boolean saved, List<Row> rows, Long uploadNo) {

        public Result withUploadNo(Long no) {
            return new Result(rejected, fileName, total, registered, changed, skipped, errors, noWork, tempSaved, saved,
                    rows, no);
        }
    }

    private ExcelUploadResult() {
    }

    /** 저장 중에 난 업무 오류에 행 번호를 붙여 다시 던진다. 트랜잭션은 그대로 전체 취소된다 */
    public static void saveRow(int rowNo, Runnable save) {
        try {
            save.run();
        } catch (ResponseStatusException e) {
            throw new ResponseStatusException(e.getStatusCode(), rowNo + "행: " + e.getReason(), e);
        }
    }

    public static Result rejected(String fileName, String reason) {
        return new Result(reason, fileName, 0, 0, 0, 0, 0, 0, 0, false, List.of(), null);
    }

    public static Result summarize(String fileName, List<? extends Checked<?>> checked, boolean saved) {
        int registered = 0;
        int changed = 0;
        int skipped = 0;
        int errors = 0;
        int noWork = 0;
        int tempSaved = 0;
        List<Row> rows = new ArrayList<>();
        for (Checked<?> item : checked) {
            switch (item.status()) {
                case ExcelRuleService.NEW -> registered++;
                case ExcelRuleService.CHANGE -> changed++;
                case ExcelRuleService.SKIP -> skipped++;
                case ExcelRuleService.ERROR -> errors++;
                case ExcelRuleService.TEMP -> tempSaved++;
                default -> noWork++;
            }
            rows.add(new Row(item.rowNo(), item.work(), item.name(), item.status(), item.message()));
        }
        return new Result(null, fileName, checked.size(), registered, changed, skipped, errors, noWork, tempSaved, saved, rows, null);
    }

    /** 건너뜀, 임시저장 사유, 오류만 오류 내역에 남긴다 */
    public static List<Entry> entries(List<? extends Checked<?>> checked) {
        List<Entry> entries = new ArrayList<>();
        for (Checked<?> item : checked) {
            if (ExcelRuleService.SKIP.equals(item.status())) {
                entries.add(new Entry(item.rowNo(), item.work(), ExcelErrorRow.RESULT_SKIPPED, item.message(),
                        item.values()));
            } else if (ExcelRuleService.TEMP.equals(item.status()) && !item.message().isEmpty()) {
                entries.add(new Entry(item.rowNo(), item.work(), ExcelErrorRow.RESULT_TEMP_SAVED, item.message(),
                        item.values()));
            } else if (ExcelRuleService.ERROR.equals(item.status())) {
                entries.add(new Entry(item.rowNo(), item.work(), ExcelErrorRow.RESULT_EXCLUDED, item.message(),
                        item.values()));
            }
        }
        return entries;
    }
}
