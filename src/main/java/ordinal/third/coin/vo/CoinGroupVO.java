package ordinal.third.coin.vo;

import lombok.Data;

import java.util.List;

@Data
public class CoinGroupVO {
    private String grp2No;
    private String grp2Name;
    private List<CoinCntrVO> cntrs;

    public int getCntrCount() {
        return cntrs.size();
    }

    public int getCoinCount() {
        return cntrs.stream().mapToInt(CoinCntrVO::getCoinCount).sum();
    }

    public int getYearCount() {
        return cntrs.stream().mapToInt(CoinCntrVO::getYearCount).sum();
    }
}
