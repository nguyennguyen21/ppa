package makko.dev.infrastructure.parser;
import org.springframework.stereotype.Component;
import java.util.Set;

@Component
public class CParser extends AbstractCLikeParser {
    @Override
    public Set<String> supportedLanguages() { return Set.of("c"); }
}