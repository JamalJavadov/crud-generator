package com.camal.crudgeneratorlatest.crudgen.core.gen;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.model.EntityInfo;
import com.camal.crudgeneratorlatest.crudgen.core.model.RelationInfo;
import com.camal.crudgeneratorlatest.crudgen.core.model.ScalarFieldInfo;
import com.camal.crudgeneratorlatest.crudgen.core.util.JavaFileWriter;
import com.squareup.javapoet.*;
import org.springframework.util.StringUtils;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public class SpecificationGenerator {

    private final CrudGenProperties props;
    private final Path outRoot;

    public SpecificationGenerator(CrudGenProperties props, Path outRoot) {
        this.props = props;
        this.outRoot = outRoot;
    }

    public void generate(List<EntityInfo> entities, Map<Class<?>, EntityInfo> byClass) throws IOException {
        String pkg = props.getBasePackage() + ".spec";
        String dtoPkg = props.getBasePackage() + ".dto";

        ClassName specification = ClassName.get("org.springframework.data.jpa.domain", "Specification");
        ClassName predicate = ClassName.get("jakarta.persistence.criteria", "Predicate");
        ClassName joinType = ClassName.get("jakarta.persistence.criteria", "JoinType");
        ClassName stringUtils = ClassName.get(StringUtils.class);

        for (EntityInfo e : entities) {
            ClassName entity = ClassName.get(e.entityPackage(), e.entitySimpleName());
            ClassName criteria = ClassName.get(dtoPkg, e.entitySimpleName() + "SearchCriteria");

            TypeName specEntity = ParameterizedTypeName.get(specification, entity);
            TypeName listPred = ParameterizedTypeName.get(ClassName.get(List.class), predicate);

            MethodSpec.Builder byCriteria = MethodSpec.methodBuilder("byCriteria")
                    .addModifiers(Modifier.PUBLIC, Modifier.STATIC)
                    .returns(specEntity)
                    .addParameter(criteria, "c")
                    .addStatement("return (root, query, cb) -> {")
                    .addStatement("  if (c == null) return cb.conjunction()")
                    .addStatement("  $T predicates = new $T<>()", listPred, ArrayList.class);

            // id
            byCriteria.addStatement("  if (c.getId() != null) predicates.add(cb.equal(root.get($S), c.getId()))", e.idFieldName());

            // scalars
            for (ScalarFieldInfo sf : e.scalarFields()) {
                String fn = sf.fieldName();
                Class<?> ft = sf.fieldType();

                if (ft == String.class) {
                    byCriteria.addStatement("  if ($T.hasText(c.get$L())) predicates.add(cb.like(cb.lower(root.get($S)), $S + c.get$L().toLowerCase() + $S))",
                            stringUtils, upperFirst(fn), fn, "%", upperFirst(fn), "%");
                } else {
                    byCriteria.addStatement("  if (c.get$L() != null) predicates.add(cb.equal(root.get($S), c.get$L()))",
                            upperFirst(fn), fn, upperFirst(fn));
                }
            }

            // relations by ids
            for (RelationInfo r : e.relations()) {
                if (!r.owning()) continue;
                EntityInfo target = byClass.get(r.targetEntity());
                if (target == null) continue;

                String rel = r.fieldName();
                String targetId = target.idFieldName();

                if (!r.collection()) {
                    byCriteria.addStatement("  if (c.get$L() != null) predicates.add(cb.equal(root.join($S, $T.INNER).get($S), c.get$L()))",
                            upperFirst(rel + "Id"), rel, joinType, targetId, upperFirst(rel + "Id"));
                } else {
                    // ids list
                    byCriteria.addStatement("  if (c.get$L() != null && !c.get$L().isEmpty()) {", upperFirst(rel + "Ids"), upperFirst(rel + "Ids"));
                    byCriteria.addStatement("    query.distinct(true)");
                    byCriteria.addStatement("    predicates.add(root.join($S, $T.INNER).get($S).in(c.get$L()))", rel, joinType, targetId, upperFirst(rel + "Ids"));
                    byCriteria.addStatement("  }");
                }
            }

            byCriteria.addStatement("  return cb.and(predicates.toArray(new $T[0]))", predicate);
            byCriteria.addStatement("};");

            TypeSpec specs = TypeSpec.classBuilder(e.entitySimpleName() + "Specifications")
                    .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
                    .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", "crudgen").build())
                    .addMethod(MethodSpec.constructorBuilder().addModifiers(Modifier.PRIVATE).build())
                    .addMethod(byCriteria.build())
                    .build();

            JavaFileWriter.write(JavaFile.builder(pkg, specs).build(), outRoot, props.isOverwrite());
        }
    }

    private String upperFirst(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
