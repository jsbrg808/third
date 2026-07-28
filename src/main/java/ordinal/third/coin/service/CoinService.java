package ordinal.third.coin.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import ordinal.third.code.mapper.CodeMapper;
import ordinal.third.coin.mapper.CoinMapper;
import ordinal.third.code.vo.CodeVO;
import ordinal.third.coin.vo.CoinCntrVO;
import ordinal.third.coin.vo.CoinGroupVO;
import ordinal.third.coin.vo.CoinVO;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CoinService {

    private final CoinMapper coinMapper;
    private final CodeMapper codeMapper;

    public List<CoinGroupVO> selectCoinList(CoinVO vo) {
        List<CodeVO> grp2Codes = codeMapper.list();
        List<CoinVO> allCoins = coinMapper.list(vo);

        List<CoinGroupVO> groups = new ArrayList<>();
        for (CodeVO grp2 : grp2Codes) {
            Map<String, CoinCntrVO> cntrMap = new LinkedHashMap<>();
            List<CoinCntrVO> cntrs = new ArrayList<>();

            for (CoinVO coin : allCoins) {
                if (!grp2.getCodeNo().equals(coin.getGrp2No())) {
                    continue;
                }
                cntrMap.computeIfAbsent(coin.getCntrNo(), k -> {
                    CoinCntrVO c = new CoinCntrVO();
                    c.setCntrNo(k);
                    c.setCntrName(coin.getCntrName());
                    c.setCoins(new ArrayList<>());
                    cntrs.add(c);
                    return c;
                }).getCoins().add(coin);
            }

            CoinGroupVO group = new CoinGroupVO();
            group.setGrp2No(grp2.getCodeNo());
            group.setGrp2Name(grp2.getCodeName());
            group.setCntrs(cntrs);
            groups.add(group);
        }
        return groups;
    }
}
