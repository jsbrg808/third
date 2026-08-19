package ordinal.third.coin.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import ordinal.third.coin.service.CoinService;
import ordinal.third.coin.vo.CoinContVO;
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
        List<CoinContVO> coinConts = coinService.selectCoinList(coinVO);
        int totalCtrys = coinConts.stream().mapToInt(CoinContVO::getCtryCount).sum();
        int totalCoins = coinConts.stream().mapToInt(CoinContVO::getCoinCount).sum();
        int totalYears = coinConts.stream().mapToInt(CoinContVO::getYearCount).sum();
        model.addAttribute("coinConts", coinConts);
        model.addAttribute("totalCtrys", totalCtrys);
        model.addAttribute("totalCoins", totalCoins);
        model.addAttribute("totalYears", totalYears);
        return "coin/coinList";
    }
}
