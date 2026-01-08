package com.camal.crudgeneratorlatest.crudgen.core.gen;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.model.EntityInfo;
import com.camal.crudgeneratorlatest.crudgen.core.util.JavaFileWriter;
import com.squareup.javapoet.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class RepositoryGenerator {

    private final CrudGenProperties props;
    private final Path outRoot;

    public RepositoryGenerator(CrudGenProperties props, Path outRoot) {
        this.props = props;
        this.outRoot = outRoot;
    }

    public void generate(List<EntityInfo> entities) throws IOException {
        String pkg = props.getBasePackage() + ".repository";

        for (EntityInfo e : entities) {
            ClassName entityType = ClassName.get(e.entityPackage(), e.entitySimpleName());
            TypeName idType = TypeName.get(e.idType()).box();

            TypeName jpaRepo = ParameterizedTypeName.get(
                    ClassName.get(JpaRepository.class),
                    entityType,
                    idType
            );

            TypeName specExec = ParameterizedTypeName.get(
                    ClassName.get(JpaSpecificationExecutor.class),
                    entityType
            );

            TypeSpec repo = TypeSpec.interfaceBuilder(e.entitySimpleName() + "Repository")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", "crudgen").build())
                    .addSuperinterface(jpaRepo)
                    .addSuperinterface(specExec)
                    .addJavadoc("Auto-generated CRUD repository for {@link $T}.\n", entityType)
                    .build();

            JavaFileWriter.write(JavaFile.builder(pkg, repo).build(), outRoot, props.isOverwrite());
        }
    }
}
