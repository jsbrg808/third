package ordinal.third.pogo.controller;

import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import ordinal.third.pogo.service.Pogo5pcExcelService;
import ordinal.third.pogo.service.Pogo5yExcelService;
import ordinal.third.pogo.service.PogoService;
import ordinal.third.pogo.service.PokedexService;
import ordinal.third.pogo.service.PokedexUpdateException;
import ordinal.third.pogo.vo.Pogo5TableVO;
import ordinal.third.pogo.vo.Pogo5yCellUpdate;
import ordinal.third.pogo.vo.Pogo5deVO;
import ordinal.third.pogo.vo.PokedexStepResult;
import ordinal.third.pogo.vo.PokedexUpdateRequest;
import ordinal.third.pogo.vo.PokedexUpdateResponse;
import ordinal.third.pogo.vo.PokedexUpdateStep;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.support.SessionStatus;

@Controller
@RequiredArgsConstructor
public class PogoController {

    private final PogoService pogoService;
    private final Pogo5pcExcelService excelService;
    private final Pogo5yExcelService pogo5yExcelService;
    private final PokedexService pokedexService;

    /* ===== 5f / 5s / 5t (공통) ===== */

    @GetMapping("/pogo/{tbl:5[fst]}")
    public String pogo5List(@PathVariable String tbl, Pogo5TableVO vo, Model model) {
        String origSrchNm = vo.getSrchNm();
        model.addAttribute("pogo5TableList", pogoService.selectPogo5TableList(tbl, vo));
        model.addAttribute("tbl", tbl);
        if (origSrchNm != null && !origSrchNm.isBlank()) {
            model.addAttribute("srchNm", origSrchNm);
        }
        return "pogo/pogo5TableList";
    }

    @PostMapping("/pogo/{tbl:5[fst]}/append")
    public String appendPogo5(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status) {
        pogoService.appendPogo5Table(tbl, vo);
        status.setComplete();
        return "redirect:/pogo/" + tbl;
    }

    @PostMapping("/pogo/{tbl:5[fst]}/update")
    public String updatePogo5(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status) {
        pogoService.updatePogo5Table(tbl, vo);
        status.setComplete();
        return "redirect:/pogo/" + tbl + "#srlNo" + vo.getSrlNo();
    }

    @PostMapping("/pogo/{tbl:5[fst]}/delete")
    public String deletePogo5(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status) {
        pogoService.deletePogo5Table(tbl, vo);
        status.setComplete();
        return "redirect:/pogo/" + tbl + "#srlNo" + vo.getSrlNo();
    }

    @PostMapping("/pogo/{tbl:5[fst]}/insert")
    public String insertPogo5(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status) {
        pogoService.insertPogo5Table(tbl, vo);
        status.setComplete();
        return "redirect:/pogo/" + tbl + "#srlNo" + vo.getSrlNo();
    }

    /* ===== 읽기 전용 ===== */

    @GetMapping("/pogo/5de")
    public String pogo5deList(Model model) {
        List<Pogo5deVO> list = pogoService.selectPogo5deList();
        model.addAttribute("pogo5deList", list);
        return "pogo/pogo5deList";
    }

    /* ===== Excel 다운로드 ===== */

    @GetMapping("/pogo/5pc")
    public String pogo5pcPreview(Model model) throws Exception {
        model.addAttribute("preview", excelService.preview());
        return "pogo/pogoExcelPreview";
    }

    @GetMapping("/pogo/5pc/download")
    public void downloadPogo5pc(HttpServletResponse response) throws Exception {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" +
            URLEncoder.encode("포고 5pc.xlsx", StandardCharsets.UTF_8).replace("+", "%20"));
        excelService.write(response.getOutputStream());
    }

    @GetMapping("/pogo/5y")
    public String pogo5yPreview(Model model) throws Exception {
        model.addAttribute("preview", pogo5yExcelService.preview());
        return "pogo/pogoExcelPreview";
    }

    @PostMapping("/pogo/5y/cell")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> savePogo5yCell(@RequestBody Pogo5yCellUpdate update) {
        try {
            pogo5yExcelService.saveCell(update);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/pogo/5y/download")
    public void downloadPogo5y(HttpServletResponse response) throws Exception {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" +
            URLEncoder.encode("포고 5y.xlsx", StandardCharsets.UTF_8).replace("+", "%20"));
        pogo5yExcelService.write(response.getOutputStream());
    }

    @GetMapping("/pogo/dex")
    public String pokedexPage() {
        return "pogo/pokedex";
    }

    @PostMapping("/pogo/dex/update")
    @ResponseBody
    public ResponseEntity<PokedexUpdateResponse> updatePokedex(
            @ModelAttribute PokedexUpdateRequest request) {
        PokedexUpdateResponse response = new PokedexUpdateResponse();
        try {
            for (PokedexUpdateStep step : PokedexUpdateStep.values()) {
                if (!request.selects(step)) {
                    continue;
                }
                PokedexStepResult result = runPokedexStep(step);
                response.put(step, result);
                if (!result.isOk()) {
                    response.fail(result.getMessage());
                    return ResponseEntity.status(500).body(response);
                }
            }

            if (request.isUnspecified() && response.getStep1() != null) {
                response.setStatus(response.getStep1().getStatus());
            }

            response.succeed();
            return ResponseEntity.ok(response);
        } catch (PokedexUpdateException e) {
            response.put(e.getStep(), e.toStepResult());
            response.fail(e.getMessage());
            return ResponseEntity.status(500).body(response);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(
                    PokedexUpdateResponse.failure("오류 발생: " + e.getMessage()));
        }
    }

    private PokedexStepResult runPokedexStep(PokedexUpdateStep step) throws Exception {
        return switch (step) {
            case STEP1 -> pokedexService.downloadPokedexJson();
            case STEP1_5 -> pokedexService.processPokedexStep1_5();
            case STEP1_6 -> pokedexService.processPokedexStep1_6();
            case STEP2 -> pokedexService.processPokedexStep2();
            case STEP2_5 -> pokedexService.processPokedexStep2_5();
            case STEP3 -> pokedexService.importPokedexStep3();
            case STEP3_1 -> pokedexService.processPokedexStep3_1();
            case MOVE_SETS -> pokedexService.processCalcyDexMoveSets();
        };
    }

}
