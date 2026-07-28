package ordinal.third.coin.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import ordinal.third.coin.service.CoinService;
import ordinal.third.coin.vo.CoinGroupVO;
import ordinal.third.coin.vo.CoinVO;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class CoinController {

    private final CoinService coinService;

    @GetMapping("/coin")
    public String coinList(CoinVO coinVO, Model model) {
        List<CoinGroupVO> coinGroups = coinService.selectCoinList(coinVO);
        int totalCntrs = coinGroups.stream().mapToInt(CoinGroupVO::getCntrCount).sum();
        int totalCoins = coinGroups.stream().mapToInt(CoinGroupVO::getCoinCount).sum();
        int totalYears = coinGroups.stream().mapToInt(CoinGroupVO::getYearCount).sum();
        model.addAttribute("coinGroups", coinGroups);
        model.addAttribute("totalCntrs", totalCntrs);
        model.addAttribute("totalCoins", totalCoins);
        model.addAttribute("totalYears", totalYears);
        return "coin/coinList";
    }
}
