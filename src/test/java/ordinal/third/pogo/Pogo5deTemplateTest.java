package ordinal.third.pogo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import ordinal.third.pogo.vo.Pogo5deVO;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.templateresolver.SpringResourceTemplateResolver;
import org.thymeleaf.templatemode.TemplateMode;

class Pogo5deTemplateTest {

    @Test
    void rendersEveryEvoValueInMaleFemaleAndGenderlessBodyCells() {
        Pogo5deVO row = new Pogo5deVO();
        row.setName("테스트");
        row.setPogo5fDup("f-dup");
        row.setPogo5fEvo(",1");
        row.setPogo5sDup("s-dup");
        row.setPogo5sEvo("1");
        row.setPogo5tDup("t-dup");
        row.setPogo5tEvo("1,,2");

        Context context = new Context();
        context.setVariable("pogo5deList", List.of(row));

        TemplateSpec body = new TemplateSpec(
            "pogo/pogo5deList", Set.of("body"), TemplateMode.HTML, null);
        Document document = Jsoup.parse(templateEngine().process(body, context));
        Element table = document.selectFirst("table");
        assertThat(table).isNotNull();
        assertThat(table.select("thead th")).hasSize(7);
        assertThat(table.select("thead th[colspan=\"3\"]")).extracting(Element::text)
            .containsExactly("5f evo", "5s evo", "5t evo");
        assertThat(table.select("colgroup col")).hasSize(13);
        assertThat(table.select("colgroup col[width=\"5%\"]")).hasSize(9);
        assertThat(table.select("tbody tr td")).extracting(Element::text)
            .containsExactly(
                "테스트",
                "f-dup", "", "1", "",
                "s-dup", "1", "", "",
                "t-dup", "1", "", "2"
            );
    }

    private TemplateEngine templateEngine() {
        StaticApplicationContext applicationContext = new StaticApplicationContext();
        SpringResourceTemplateResolver resolver = new SpringResourceTemplateResolver();
        resolver.setApplicationContext(applicationContext);
        resolver.setPrefix("classpath:/templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(false);

        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }
}
