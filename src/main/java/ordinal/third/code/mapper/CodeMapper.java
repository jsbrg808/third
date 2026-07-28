package ordinal.third.code.mapper;

import ordinal.third.code.vo.CodeVO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface CodeMapper {
    List<CodeVO> list();
}
