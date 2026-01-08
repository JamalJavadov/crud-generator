package com.camal.crudgeneratorlatest.crudgen.core;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.gen.*;
import com.camal.crudgeneratorlatest.crudgen.core.model.EntityInfo;
import com.camal.crudgeneratorlatest.crudgen.core.util.Naming;
import com.camal.crudgeneratorlatest.crudgen.core.util.TextFileWriter;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
public class CrudGenerator implements ApplicationRunner {

    private final CrudGenProperties props;
    private final ApplicationContext context;

    public CrudGenerator(CrudGenProperties props, ApplicationContext context) {
        this.props = props;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Path outRoot = Path.of(props.getOutputDir()).toAbsolutePath().normalize(); // .../generated-src/main/java

        EntityScanner scanner = new EntityScanner();
        EntityIntrospector introspector = new EntityIntrospector();

        List<Class<?>> entities = scanner.findEntities(props.getEntityPackage());
        List<EntityInfo> entityInfos = entities.stream()
                .map(introspector::toEntityInfo)
                .toList();

        Map<Class<?>, EntityInfo> byClass = entityInfos.stream()
                .collect(Collectors.toMap(EntityInfo::entityClass, x -> x));

        System.out.println("🔎 Found entities: " + entityInfos.stream().map(EntityInfo::entitySimpleName).toList());
        System.out.println("📦 Output dir: " + outRoot);

        // Support files + templates (wrapper, exception handler, docker-compose, flyway baseline, etc.)
        if (props.getGenerate().isSupportFiles()) {
            new SupportFilesGenerator(props, outRoot).generate();
        }

        if (props.getGenerate().isDto()) {
            new DtoGenerator(props, outRoot).generate(entityInfos, byClass);
        }
        if (props.getGenerate().isMapper()) {
            new MapperGenerator(props, outRoot).generate(entityInfos, byClass);
        }

        // Filtering/search specifications
        new SpecificationGenerator(props, outRoot).generate(entityInfos, byClass);

        if (props.getGenerate().isRepository()) {
            new RepositoryGenerator(props, outRoot).generate(entityInfos);
        }
        if (props.getGenerate().isService()) {
            new ServiceGenerator(props, outRoot).generate(entityInfos, byClass);
        }
        if (props.getGenerate().isController()) {
            new ControllerGenerator(props, outRoot).generate(entityInfos);
        }

        // Integration tests (generated-src/test/java)
        generateIntegrationTests(entityInfos, outRoot);

        System.out.println("✅ CRUD generation completed.");

        if (props.isExitAfterGenerate()) {
            int code = SpringApplication.exit(context, () -> 0);
            System.exit(code);
        }
    }

    private void generateIntegrationTests(List<EntityInfo> entityInfos, Path mainJavaOutRoot) throws Exception {
        // mainJavaOutRoot: .../generated-src/main/java
        Path mainDir = mainJavaOutRoot.getParent(); // .../generated-src/main
        Path testJavaRoot = mainDir.resolve("test/java"); // .../generated-src/main/test/java
        String basePkg = props.getBasePackage();

        for (EntityInfo e : entityInfos) {
            String entity = e.entitySimpleName();
            String pkg = basePkg + ".controller";
            String relPath = pkg.replace('.', '/') + "/" + entity + "ControllerIT.java";

            String apiPath = "/api/" + Naming.pluralize(entity);

            String content = """
                    package %s;

                    import org.junit.jupiter.api.Test;
                    import org.springframework.beans.factory.annotation.Autowired;
                    import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
                    import org.springframework.boot.test.context.SpringBootTest;
                    import org.springframework.test.context.ActiveProfiles;
                    import org.springframework.test.web.servlet.MockMvc;

                    import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
                    import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

                    @SpringBootTest
                    @AutoConfigureMockMvc(addFilters = false)
                    @ActiveProfiles("test")
                    class %sControllerIT {

                        @Autowired MockMvc mvc;

                        @Test
                        void list_returns200() throws Exception {
                            mvc.perform(get("%s"))
                                    .andExpect(status().isOk());
                        }
                    }
                    """.formatted(pkg, entity, apiPath);

            TextFileWriter.write(testJavaRoot.resolve(relPath), content, props.isOverwrite());
        }
    }
}
