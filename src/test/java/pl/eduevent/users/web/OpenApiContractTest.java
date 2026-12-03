package pl.eduevent.users.web;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.IUserProfile;

@WebMvcTest(useDefaultFilters = false, excludeAutoConfiguration = UserDetailsServiceAutoConfiguration.class,
        includeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX, pattern = "pl\\.eduevent\\.users\\.web\\..*Controller"))
class OpenApiContractTest {
    @MockitoBean IAuth auth;
    @MockitoBean IUserProfile profiles;
    @Autowired RequestMappingHandlerMapping handlerMapping;

    @Test
    void documentsEveryModuleRouteAndResolvesEveryReference() throws IOException {
        JsonNode spec;
        try (var source = new ClassPathResource("static/openapi/module-1.yaml").getInputStream()) {
            Object yaml = new Yaml(new SafeConstructor(new LoaderOptions())).load(source);
            spec = new ObjectMapper().valueToTree(yaml);
        }
        Set<String> published = new HashSet<>();
        spec.required("paths").properties().forEach(path ->
                path.getValue().propertyNames().forEach(method ->
                        published.add(method.toUpperCase(Locale.ROOT) + " " + path.getKey())));

        Set<String> registered = new HashSet<>();
        handlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            if (handler.getBeanType().getPackageName().startsWith("pl.eduevent.users.")) {
                ResponseStatus annotation = AnnotatedElementUtils.findMergedAnnotation(handler.getMethod(), ResponseStatus.class);
                int status = annotation == null ? 200 : annotation.code().value();
                for (String path : mapping.getPatternValues()) {
                    mapping.getMethodsCondition().getMethods().forEach(method -> {
                        registered.add(method + " " + path);
                        JsonNode responses = spec.path("paths").path(path).path(method.name().toLowerCase(Locale.ROOT))
                                .path("responses");
                        assertThat(responses.has(Integer.toString(status))).as("%s %s -> %s", method, path, status).isTrue();
                    });
                }
            }
        });
        assertThat(published).hasSize(13).isEqualTo(registered);
        for (JsonNode reference : spec.findValues("$ref")) {
            assertThat(reference.textValue()).startsWith("#/");
            assertThat(spec.at(reference.textValue().substring(1)).isMissingNode())
                    .as("nierozwiązane odwołanie %s", reference.textValue()).isFalse();
        }
    }
}
