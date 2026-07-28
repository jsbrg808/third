package ordinal.third.pogo.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import ordinal.third.pogo.vo.Pogo1yVO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface Pogo1yMapper {
    List<Pogo1yVO> list();

    void upsertPokedex4Cell(
        @Param("no") Integer no,
        @Param("dv") String dv,
        @Param("field") String field,
        @Param("value") String value,
        @Param("ivValue") Integer ivValue);
}
