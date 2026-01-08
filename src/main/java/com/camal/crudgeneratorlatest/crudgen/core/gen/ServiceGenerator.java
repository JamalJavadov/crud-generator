package com.camal.crudgeneratorlatest.crudgen.core.gen;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.model.EntityInfo;
import com.camal.crudgeneratorlatest.crudgen.core.model.RelationInfo;
import com.camal.crudgeneratorlatest.crudgen.core.util.JavaFileWriter;
import com.camal.crudgeneratorlatest.crudgen.core.util.Naming;
import com.squareup.javapoet.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;

public class ServiceGenerator {

    private final CrudGenProperties props;
    private final Path outRoot;

    public ServiceGenerator(CrudGenProperties props, Path outRoot) {
        this.props = props;
        this.outRoot = outRoot;
    }

    public void generate(List<EntityInfo> entities, Map<Class<?>, EntityInfo> byClass) throws IOException {
        String pkg = props.getBasePackage() + ".service";
        String repoPkg = props.getBasePackage() + ".repository";
        String dtoPkg = props.getBasePackage() + ".dto";
        String mapperPkg = props.getBasePackage() + ".mapper";
        String specPkg = props.getBasePackage() + ".spec";
        String supportPkg = props.getBasePackage() + ".support";

        ClassName rnfe = ClassName.get(supportPkg, "ResourceNotFoundException");
        ClassName pageResp = ClassName.get(supportPkg, "PageResponse");
        ClassName requiredArgs = ClassName.get("lombok", "RequiredArgsConstructor");

        for (EntityInfo e : entities) {
            ClassName entityType = ClassName.get(e.entityPackage(), e.entitySimpleName());
            TypeName idType = TypeName.get(e.idType()).box();

            ClassName repoType = ClassName.get(repoPkg, e.entitySimpleName() + "Repository");
            ClassName mapperType = ClassName.get(mapperPkg, e.entitySimpleName() + "Mapper");
            ClassName specsType = ClassName.get(specPkg, e.entitySimpleName() + "Specifications");

            ClassName createDto = ClassName.get(dtoPkg, e.entitySimpleName() + "CreateRequest");
            ClassName updateDto = ClassName.get(dtoPkg, e.entitySimpleName() + "UpdateRequest");
            ClassName patchDto  = ClassName.get(dtoPkg, e.entitySimpleName() + "PatchRequest");
            ClassName respDto   = ClassName.get(dtoPkg, e.entitySimpleName() + "Response");
            ClassName criteriaDto = ClassName.get(dtoPkg, e.entitySimpleName() + "SearchCriteria");
            ClassName bulkUpdateItem = ClassName.get(dtoPkg, e.entitySimpleName() + "BulkUpdateItem");

            String repoField = Naming.lowerFirst(e.entitySimpleName()) + "Repository";
            String mapperField = Naming.lowerFirst(e.entitySimpleName()) + "Mapper";

            TypeSpec.Builder tb = TypeSpec.classBuilder(e.entitySimpleName() + "Service")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Service.class)
                    .addAnnotation(requiredArgs)
                    .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", "crudgen").build());

            tb.addField(FieldSpec.builder(repoType, repoField, Modifier.PRIVATE, Modifier.FINAL).build());
            tb.addField(FieldSpec.builder(mapperType, mapperField, Modifier.PRIVATE, Modifier.FINAL).build());

            // relation repos
            for (RelationInfo r : e.relations()) {
                if (!r.owning()) continue;
                EntityInfo target = byClass.get(r.targetEntity());
                if (target == null) continue;

                ClassName targetRepoType = ClassName.get(repoPkg, target.entitySimpleName() + "Repository");
                String targetRepoField = Naming.lowerFirst(target.entitySimpleName()) + "Repository";

                if (tb.fieldSpecs.stream().noneMatch(f -> f.name.equals(targetRepoField))) {
                    tb.addField(FieldSpec.builder(targetRepoType, targetRepoField, Modifier.PRIVATE, Modifier.FINAL).build());
                }
            }

            // create
            tb.addMethod(MethodSpec.methodBuilder("create")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Transactional.class)
                    .returns(respDto)
                    .addParameter(createDto, "dto")
                    .addStatement("$T entity = $N.toEntity(dto)", entityType, mapperField)
                    .addStatement("applyRelationsPatch(entity, dto)")
                    .addStatement("$T saved = $N.save(entity)", entityType, repoField)
                    .addStatement("return $N.toResponse(saved)", mapperField)
                    .build());

            // getById
            tb.addMethod(MethodSpec.methodBuilder("getById")
                    .addModifiers(Modifier.PUBLIC)
                    .returns(respDto)
                    .addParameter(idType, "id")
                    .addStatement("$T entity = $N.findById(id).orElseThrow(() -> new $T($S + id))",
                            entityType, repoField, rnfe, e.entitySimpleName() + " not found. id=")
                    .addStatement("return $N.toResponse(entity)", mapperField)
                    .build());

            // search pageable
            TypeName prType = ParameterizedTypeName.get(pageResp, respDto);
            tb.addMethod(MethodSpec.methodBuilder("search")
                    .addModifiers(Modifier.PUBLIC)
                    .returns(prType)
                    .addParameter(criteriaDto, "criteria")
                    .addParameter(Pageable.class, "pageable")
                    .addStatement("$T<$T> page = $N.findAll($T.byCriteria(criteria), pageable)",
                            Page.class, entityType, repoField, specsType)
                    .addStatement("return $T.from(page.map($N::toResponse))", pageResp, mapperField)
                    .build());

            // PUT replace
            tb.addMethod(MethodSpec.methodBuilder("replace")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Transactional.class)
                    .returns(respDto)
                    .addParameter(idType, "id")
                    .addParameter(updateDto, "dto")
                    .addStatement("$T entity = $N.findById(id).orElseThrow(() -> new $T($S + id))",
                            entityType, repoField, rnfe, e.entitySimpleName() + " not found. id=")
                    .addStatement("$N.replace(dto, entity)", mapperField)
                    .addStatement("applyRelationsReplace(entity, dto)")
                    .addStatement("$T saved = $N.save(entity)", entityType, repoField)
                    .addStatement("return $N.toResponse(saved)", mapperField)
                    .build());

            // PATCH patch
            tb.addMethod(MethodSpec.methodBuilder("patch")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Transactional.class)
                    .returns(respDto)
                    .addParameter(idType, "id")
                    .addParameter(patchDto, "dto")
                    .addStatement("$T entity = $N.findById(id).orElseThrow(() -> new $T($S + id))",
                            entityType, repoField, rnfe, e.entitySimpleName() + " not found. id=")
                    .addStatement("$N.patch(dto, entity)", mapperField)
                    .addStatement("applyRelationsPatch(entity, dto)")
                    .addStatement("$T saved = $N.save(entity)", entityType, repoField)
                    .addStatement("return $N.toResponse(saved)", mapperField)
                    .build());

            // delete
            tb.addMethod(MethodSpec.methodBuilder("delete")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Transactional.class)
                    .returns(TypeName.VOID)
                    .addParameter(idType, "id")
                    .addStatement("$T entity = $N.findById(id).orElseThrow(() -> new $T($S + id))",
                            entityType, repoField, rnfe, e.entitySimpleName() + " not found. id=")
                    .addStatement("$N.delete(entity)", repoField)
                    .build());

            // bulk create
            TypeName listResp = ParameterizedTypeName.get(ClassName.get(List.class), respDto);
            TypeName listCreate = ParameterizedTypeName.get(ClassName.get(List.class), createDto);
            tb.addMethod(MethodSpec.methodBuilder("createBulk")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Transactional.class)
                    .returns(listResp)
                    .addParameter(listCreate, "items")
                    .addStatement("if (items == null) return List.of()")
                    .addStatement("return items.stream().map(this::create).toList()")
                    .build());

            // bulk replace
            TypeName listBulk = ParameterizedTypeName.get(ClassName.get(List.class), bulkUpdateItem);
            tb.addMethod(MethodSpec.methodBuilder("replaceBulk")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Transactional.class)
                    .returns(listResp)
                    .addParameter(listBulk, "items")
                    .addStatement("if (items == null) return List.of()")
                    .addStatement("return items.stream().map(it -> replace(it.getId(), it.getUpdate())).toList()")
                    .build());

            // deleteByIds
            TypeName listIds = ParameterizedTypeName.get(ClassName.get(List.class), idType);
            tb.addMethod(MethodSpec.methodBuilder("deleteByIds")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(Transactional.class)
                    .returns(TypeName.VOID)
                    .addParameter(listIds, "ids")
                    .addStatement("if (ids == null || ids.isEmpty()) return")
                    .addStatement("var found = $N.findAllById(ids)", repoField)
                    .beginControlFlow("if (found.size() != ids.size())")
                    .addStatement("throw new $T($S + ids)", rnfe, "Some ids not found: ")
                    .endControlFlow()
                    .addStatement("$N.deleteAll(found)", repoField)
                    .build());

            // relations helpers
            tb.addMethod(buildApplyRelationsPatch(e, byClass, repoPkg, rnfe, entityType, createDto, "dto"));
            tb.addMethod(buildApplyRelationsPatch(e, byClass, repoPkg, rnfe, entityType, patchDto, "dto"));
            tb.addMethod(buildApplyRelationsReplace(e, byClass, repoPkg, rnfe, entityType, updateDto, "dto"));

            JavaFileWriter.write(JavaFile.builder(pkg, tb.build()).build(), outRoot, props.isOverwrite());
        }
    }

    private MethodSpec buildApplyRelationsPatch(
            EntityInfo e,
            Map<Class<?>, EntityInfo> byClass,
            String repoPkg,
            ClassName rnfe,
            ClassName entityType,
            ClassName dtoType,
            String dtoVar
    ) {
        MethodSpec.Builder m = MethodSpec.methodBuilder("applyRelationsPatch")
                .addModifiers(Modifier.PRIVATE)
                .returns(TypeName.VOID)
                .addParameter(entityType, "entity")
                .addParameter(dtoType, dtoVar);

        for (RelationInfo r : e.relations()) {
            if (!r.owning()) continue;
            EntityInfo target = byClass.get(r.targetEntity());
            if (target == null) continue;

            String targetRepoField = Naming.lowerFirst(target.entitySimpleName()) + "Repository";
            ClassName targetEntityType = ClassName.get(target.entityPackage(), target.entitySimpleName());
            TypeName targetIdType = TypeName.get(target.idType()).box();

            String setter = "set" + upperFirst(r.fieldName());

            if (!r.collection()) {
                String getter = "get" + upperFirst(r.fieldName() + "Id");
                m.addStatement("$T relId = $N.$N()", targetIdType, dtoVar, getter);
                m.beginControlFlow("if (relId != null)");
                m.addStatement("$T rel = $N.findById(relId).orElseThrow(() -> new $T($S + relId))",
                        targetEntityType, targetRepoField, rnfe, target.entitySimpleName() + " not found. id=");
                m.addStatement("entity.$N(rel)", setter);
                m.endControlFlow();
            } else {
                String getter = "get" + upperFirst(r.fieldName() + "Ids");
                TypeName listIdType = ParameterizedTypeName.get(ClassName.get(List.class), targetIdType);
                m.addStatement("$T ids = $N.$N()", listIdType, dtoVar, getter);

                m.beginControlFlow("if (ids != null)");
                m.addStatement("$T uniqueIds = new $T<>(ids)",
                        ParameterizedTypeName.get(ClassName.get(Set.class), targetIdType),
                        HashSet.class);

                TypeName foundListType = ParameterizedTypeName.get(ClassName.get(List.class), targetEntityType);
                m.addStatement("$T found = $N.findAllById(uniqueIds)", foundListType, targetRepoField);
                m.beginControlFlow("if (found.size() != uniqueIds.size())");
                m.addStatement("throw new $T($S + uniqueIds)", rnfe, "Some " + target.entitySimpleName() + " ids not found: ");
                m.endControlFlow();

                // collection type (List/Set) seçimi səndə RelationInfo-da necə tutulubsa ona görə uyğunlaşır.
                m.addStatement("entity.$N(new $T<>(found))", setter, ArrayList.class);
                m.endControlFlow();
            }
        }

        return m.build();
    }

    private MethodSpec buildApplyRelationsReplace(
            EntityInfo e,
            Map<Class<?>, EntityInfo> byClass,
            String repoPkg,
            ClassName rnfe,
            ClassName entityType,
            ClassName dtoType,
            String dtoVar
    ) {
        MethodSpec.Builder m = MethodSpec.methodBuilder("applyRelationsReplace")
                .addModifiers(Modifier.PRIVATE)
                .returns(TypeName.VOID)
                .addParameter(entityType, "entity")
                .addParameter(dtoType, dtoVar);

        for (RelationInfo r : e.relations()) {
            if (!r.owning()) continue;
            EntityInfo target = byClass.get(r.targetEntity());
            if (target == null) continue;

            String targetRepoField = Naming.lowerFirst(target.entitySimpleName()) + "Repository";
            ClassName targetEntityType = ClassName.get(target.entityPackage(), target.entitySimpleName());
            TypeName targetIdType = TypeName.get(target.idType()).box();

            String setter = "set" + upperFirst(r.fieldName());

            if (!r.collection()) {
                String getter = "get" + upperFirst(r.fieldName() + "Id");
                m.addStatement("$T relId = $N.$N()", targetIdType, dtoVar, getter);

                m.beginControlFlow("if (relId == null)");
                m.addStatement("entity.$N(null)", setter);
                m.nextControlFlow("else");
                m.addStatement("$T rel = $N.findById(relId).orElseThrow(() -> new $T($S + relId))",
                        targetEntityType, targetRepoField, rnfe, target.entitySimpleName() + " not found. id=");
                m.addStatement("entity.$N(rel)", setter);
                m.endControlFlow();
            } else {
                String getter = "get" + upperFirst(r.fieldName() + "Ids");
                TypeName listIdType = ParameterizedTypeName.get(ClassName.get(List.class), targetIdType);
                m.addStatement("$T ids = $N.$N()", listIdType, dtoVar, getter);

                m.beginControlFlow("if (ids == null)");
                m.addStatement("entity.$N(new $T<>())", setter, ArrayList.class);
                m.nextControlFlow("else");

                m.addStatement("$T uniqueIds = new $T<>(ids)",
                        ParameterizedTypeName.get(ClassName.get(Set.class), targetIdType),
                        HashSet.class);

                TypeName foundListType = ParameterizedTypeName.get(ClassName.get(List.class), targetEntityType);
                m.addStatement("$T found = $N.findAllById(uniqueIds)", foundListType, targetRepoField);
                m.beginControlFlow("if (found.size() != uniqueIds.size())");
                m.addStatement("throw new $T($S + uniqueIds)", rnfe, "Some " + target.entitySimpleName() + " ids not found: ");
                m.endControlFlow();

                m.addStatement("entity.$N(new $T<>(found))", setter, ArrayList.class);
                m.endControlFlow();
            }
        }

        return m.build();
    }

    private String upperFirst(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
