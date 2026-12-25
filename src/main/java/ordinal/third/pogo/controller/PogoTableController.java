package ordinal.third.pogo.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import ordinal.third.pogo.table.service.PogoService;
import ordinal.third.pogo.vo.Pogo5TableVO;
import ordinal.third.pogo.vo.Pogo5deVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.support.SessionStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequiredArgsConstructor
public class PogoTableController {

    private final PogoService pogoService;

    @GetMapping("/pogo/{tbl:5[fst]}")
    public String list(@PathVariable String tbl, Pogo5TableVO vo, Model model) {
        String originalSearchName = vo.getSrchNm();
        model.addAttribute("pogo5TableList", pogoService.selectPogo5TableList(tbl, vo));
        model.addAttribute("tbl", tbl);
        if (originalSearchName != null && !originalSearchName.isBlank()) {
            model.addAttribute("srchNm", originalSearchName);
        }
        return "pogo/pogo5TableList";
    }

    @PostMapping("/pogo/{tbl:5[fst]}/append")
    public String append(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status) {
        pogoService.appendPogo5Table(tbl, vo);
        status.setComplete();
        return "redirect:/pogo/" + tbl;
    }

    @PostMapping("/pogo/{tbl:5[fst]}/update")
    public String update(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status,
                         RedirectAttributes redirectAttributes) {
        pogoService.updatePogo5Table(tbl, vo);
        status.setComplete();
        return redirectToRow(tbl, vo, redirectAttributes);
    }

    @PostMapping("/pogo/{tbl:5[fst]}/delete")
    public String delete(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status,
                         RedirectAttributes redirectAttributes) {
        pogoService.deletePogo5Table(tbl, vo);
        status.setComplete();
        return redirectToRow(tbl, vo, redirectAttributes);
    }

    @PostMapping("/pogo/{tbl:5[fst]}/insert")
    public String insert(@PathVariable String tbl, Pogo5TableVO vo, SessionStatus status) {
        pogoService.insertPogo5Table(tbl, vo);
        status.setComplete();
        return redirectToRow(tbl, vo, null);
    }

    @GetMapping("/pogo/5de")
    public String evolutionList(Model model) {
        List<Pogo5deVO> list = pogoService.selectPogo5deList();
        model.addAttribute("pogo5deList", list);
        return "pogo/pogo5deList";
    }

    private String redirectToRow(String table, Pogo5TableVO vo, RedirectAttributes redirectAttributes) {
        if (redirectAttributes != null && vo.getSrchNm() != null && !vo.getSrchNm().isBlank()) {
            redirectAttributes.addAttribute("srchNm", vo.getSrchNm());
        }
        return "redirect:/pogo/" + table + "#srlNo" + vo.getSrlNo();
    }
}
