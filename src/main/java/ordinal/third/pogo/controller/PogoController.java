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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import ordinal.third.pogo.service.Pogo5pcExcelService;
import ordinal.third.pogo.service.Pogo1yExcelService;
import ordinal.third.pogo.service.PogoService;
import ordinal.third.pogo.service.PokedexService;
import ordinal.third.pogo.vo.Pogo5TableVO;
import ordinal.third.pogo.vo.Pogo1yCellUpdate;
import ordinal.third.pogo.vo.Pogo5deVO;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.support.SessionStatus;

@Controller
@RequiredArgsConstructor
public class PogoController {

    private final PogoService pogoService;
    private final Pogo5pcExcelService excelService;
    private final Pogo1yExcelService pogo1yExcelService;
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
        pogoService.updatePogo5TableDec(tbl, vo);
        status.setComplete();
        return "redirect:/pogo/" + tbl + "#srlNo" + vo.getSrlNo();
    }

    @PostMapping("/pogo/{tbl:5[fst]}/insert")
    public String insertPogo5(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status) {
        pogoService.updatePogo5TableInc(tbl, vo);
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

    @GetMapping("/pogo/1y")
    public String pogo1yPreview(Model model) throws Exception {
        model.addAttribute("preview", pogo1yExcelService.preview());
        model.addAttribute("moveSetsEnabled", true);
        return "pogo/pogoExcelPreview";
    }

    @PostMapping("/pogo/1y/cell")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> savePogo1yCell(@RequestBody Pogo1yCellUpdate update) {
        try {
            pogo1yExcelService.saveCell(update);
            return ResponseEntity.ok(Map.of("ok", true));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("ok", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/pogo/1y/download")
    public void downloadPogo1y(HttpServletResponse response) throws Exception {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" +
            URLEncoder.encode("포고 1y.xlsx", StandardCharsets.UTF_8).replace("+", "%20"));
        pogo1yExcelService.write(response.getOutputStream());
    }

    @GetMapping("/pokedex")
    public String pokedexPage() {
        return "pogo/pokedex";
    }

    @PostMapping("/pokedex/update")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> updatePokedex(
            @RequestParam(value = "step1", required = false) Boolean runStep1,
            @RequestParam(value = "step1_5", required = false) Boolean runStep1_5,
            @RequestParam(value = "step1_6", required = false) Boolean runStep1_6,
            @RequestParam(value = "step2", required = false) Boolean runStep2,
            @RequestParam(value = "step2_5", required = false) Boolean runStep2_5,
            @RequestParam(value = "step3", required = false) Boolean runStep3,
            @RequestParam(value = "step3_1", required = false) Boolean runStep3_1,
            @RequestParam(value = "moveSets", required = false) Boolean runMoveSets) {
        
        boolean noStepSpecified = runStep1 == null && runStep1_5 == null && runStep1_6 == null
                && runStep2 == null && runStep2_5 == null && runStep3 == null && runStep3_1 == null
                && runMoveSets == null;
        boolean doStep1 = noStepSpecified || Boolean.TRUE.equals(runStep1);
        boolean doStep1_5 = noStepSpecified || Boolean.TRUE.equals(runStep1_5);
        boolean doStep1_6 = noStepSpecified || Boolean.TRUE.equals(runStep1_6);
        boolean doStep2 = noStepSpecified || Boolean.TRUE.equals(runStep2);
        boolean doStep2_5 = noStepSpecified || Boolean.TRUE.equals(runStep2_5);
        boolean doStep3 = noStepSpecified || Boolean.TRUE.equals(runStep3);
        boolean doStep3_1 = noStepSpecified || Boolean.TRUE.equals(runStep3_1);
        boolean doMoveSets = Boolean.TRUE.equals(runMoveSets);
        
        Map<String, Object> response = new HashMap<>();
        
        try {
            if (doStep1) {
                Map<String, Object> step1Res = pokedexService.downloadPokedexJson();
                response.put("step1", step1Res);
                if (Boolean.FALSE.equals(step1Res.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", step1Res.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            if (doStep1_5) {
                Map<String, Object> step1_5Res = pokedexService.processPokedexStep1_5();
                response.put("step1_5", step1_5Res);
                if (Boolean.FALSE.equals(step1_5Res.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", step1_5Res.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            if (doStep1_6) {
                Map<String, Object> step1_6Res = pokedexService.processPokedexStep1_6();
                response.put("step1_6", step1_6Res);
                if (Boolean.FALSE.equals(step1_6Res.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", step1_6Res.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            if (doStep2) {
                Map<String, Object> step2Res = pokedexService.processPokedexStep2();
                response.put("step2", step2Res);
                if (Boolean.FALSE.equals(step2Res.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", step2Res.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            if (doStep2_5) {
                Map<String, Object> step2_5Res = pokedexService.processPokedexStep2_5();
                response.put("step2_5", step2_5Res);
                if (Boolean.FALSE.equals(step2_5Res.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", step2_5Res.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            if (doStep3) {
                Map<String, Object> step3Res = pokedexService.importPokedexStep3();
                response.put("step3", step3Res);
                if (Boolean.FALSE.equals(step3Res.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", step3Res.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            if (doStep3_1) {
                Map<String, Object> step3_1Res = pokedexService.processPokedexStep3_1();
                response.put("step3_1", step3_1Res);
                if (Boolean.FALSE.equals(step3_1Res.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", step3_1Res.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            if (doMoveSets) {
                Map<String, Object> moveSetsRes = pokedexService.processCalcyDexMoveSets();
                response.put("moveSets", moveSetsRes);
                if (Boolean.FALSE.equals(moveSetsRes.get("ok"))) {
                    response.put("ok", false);
                    response.put("message", moveSetsRes.get("message"));
                    return ResponseEntity.status(500).body(response);
                }
            }
            
            // For backward compatibility (so old UI still shows alert with 'LATEST' / 'UPDATED')
            if (noStepSpecified) {
                @SuppressWarnings("unchecked")
                Map<String, Object> step1Res = (Map<String, Object>) response.get("step1");
                if (step1Res != null) {
                    response.put("status", step1Res.get("status"));
                }
            }
            
            response.put("ok", true);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("ok", false, "message", "오류 발생: " + e.getMessage()));
        }
    }

}
