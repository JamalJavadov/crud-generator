package com.camal.crudgeneratorlatest.crudgen.core.gen;

import com.camal.crudgeneratorlatest.crudgen.config.CrudGenProperties;
import com.camal.crudgeneratorlatest.crudgen.core.model.EntityInfo;
import com.camal.crudgeneratorlatest.crudgen.core.model.RelationInfo;
import com.camal.crudgeneratorlatest.crudgen.core.util.JavaFileWriter;
import com.squareup.javapoet.*;

import javax.annotation.processing.Generated;
import javax.lang.model.element.Modifier;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public class MapperGenerator {

    private final CrudGenProperties props;
    private final Path outRoot;

    public MapperGenerator(CrudGenProperties props, Path outRoot) {
        this.props = props;
        this.outRoot = outRoot;
    }

    public void generate(List<EntityInfo> entities, Map<Class<?>, EntityInfo> byClass) throws IOException {
        String pkg = props.getBasePackage() + ".mapper";
        String dtoPkg = props.getBasePackage() + ".dto";

        ClassName mapperAnn = ClassName.get("org.mapstruct", "Mapper");
        ClassName mappingAnn = ClassName.get("org.mapstruct", "Mapping");
        ClassName beanMappingAnn = ClassName.get("org.mapstruct", "BeanMapping");
        ClassName mappingTargetAnn = ClassName.get("org.mapstruct", "MappingTarget");
        ClassName nvpms = ClassName.get("org.mapstruct", "NullValuePropertyMappingStrategy");
        ClassName reportingPolicy = ClassName.get("org.mapstruct", "ReportingPolicy");

        for (EntityInfo e : entities) {
            ClassName entity = ClassName.get(e.entityPackage(), e.entitySimpleName());
            ClassName createDto = ClassName.get(dtoPkg, e.entitySimpleName() + "CreateRequest");
            ClassName updateDto = ClassName.get(dtoPkg, e.entitySimpleName() + "UpdateRequest");
            ClassName patchDto  = ClassName.get(dtoPkg, e.entitySimpleName() + "PatchRequest");
            ClassName respDto   = ClassName.get(dtoPkg, e.entitySimpleName() + "Response");

            AnnotationSpec mapper = AnnotationSpec.builder(mapperAnn)
                    .addMember("componentModel", "$S", "spring")
                    .addMember("unmappedTargetPolicy", "$T.IGNORE", reportingPolicy)
                    .build();

            TypeSpec.Builder tb = TypeSpec.interfaceBuilder(e.entitySimpleName() + "Mapper")
                    .addModifiers(Modifier.PUBLIC)
                    .addAnnotation(mapper)
                    .addAnnotation(AnnotationSpec.builder(Generated.class).addMember("value", "$S", "crudgen").build());

            // Create -> Entity (relations ignore, id ignore)
            MethodSpec.Builder toEntity = MethodSpec.methodBuilder("toEntity")
                    .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                    .returns(entity)
                    .addParameter(createDto, "dto")
                    .addAnnotation(AnnotationSpec.builder(mappingAnn)
                            .addMember("target", "$S", e.idFieldName())
                            .addMember("ignore", "true")
                            .build());

            for (RelationInfo r : e.relations()) {
                toEntity.addAnnotation(AnnotationSpec.builder(mappingAnn)
                        .addMember("target", "$S", r.fieldName())
                        .addMember("ignore", "true")
                        .build());
            }

            // PUT replace: nulls SET_TO_NULL
            MethodSpec.Builder replace = MethodSpec.methodBuilder("replace")
                    .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                    .returns(TypeName.VOID)
                    .addAnnotation(AnnotationSpec.builder(beanMappingAnn)
                            .addMember("nullValuePropertyMappingStrategy", "$T.SET_TO_NULL", nvpms)
                            .build())
                    .addParameter(updateDto, "dto")
                    .addParameter(ParameterSpec.builder(entity, "entity")
                            .addAnnotation(mappingTargetAnn)
                            .build())
                    .addAnnotation(AnnotationSpec.builder(mappingAnn)
                            .addMember("target", "$S", e.idFieldName())
                            .addMember("ignore", "true")
                            .build());

            for (RelationInfo r : e.relations()) {
                replace.addAnnotation(AnnotationSpec.builder(mappingAnn)
                        .addMember("target", "$S", r.fieldName())
                        .addMember("ignore", "true")
                        .build());
            }

            // PATCH patch: nulls IGNORE
            MethodSpec.Builder patch = MethodSpec.methodBuilder("patch")
                    .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                    .returns(TypeName.VOID)
                    .addAnnotation(AnnotationSpec.builder(beanMappingAnn)
                            .addMember("nullValuePropertyMappingStrategy", "$T.IGNORE", nvpms)
                            .build())
                    .addParameter(patchDto, "dto")
                    .addParameter(ParameterSpec.builder(entity, "entity")
                            .addAnnotation(mappingTargetAnn)
                            .build())
                    .addAnnotation(AnnotationSpec.builder(mappingAnn)
                            .addMember("target", "$S", e.idFieldName())
                            .addMember("ignore", "true")
                            .build());

            for (RelationInfo r : e.relations()) {
                patch.addAnnotation(AnnotationSpec.builder(mappingAnn)
                        .addMember("target", "$S", r.fieldName())
                        .addMember("ignore", "true")
                        .build());
            }

            // Entity -> Response
            MethodSpec.Builder toResponse = MethodSpec.methodBuilder("toResponse")
                    .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
                    .returns(respDto)
                    .addParameter(entity, "entity")
                    .addAnnotation(AnnotationSpec.builder(mappingAnn)
                            .addMember("target", "$S", "id")
                            .addMember("source", "$S", e.idFieldName())
                            .build());

            for (RelationInfo r : e.relations()) {
                if (!r.owning()) continue;
                EntityInfo target = byClass.get(r.targetEntity());
                if (target == null) continue;

                if (!r.collection()) {
                    toResponse.addAnnotation(AnnotationSpec.builder(mappingAnn)
                            .addMember("target", "$S", r.fieldName() + "Id")
                            .addMember("source", "$S", r.fieldName() + "." + target.idFieldName())
                            .build());
                } else {
                    String methodName = r.fieldName() + "ToIds";
                    String getter = "get" + upperFirst(r.fieldName());

                    toResponse.addAnnotation(AnnotationSpec.builder(mappingAnn)
                            .addMember("target", "$S", r.fieldName() + "Ids")
                            .addMember("expression", "$S", "java(" + methodName + "(entity." + getter + "()))")
                            .build());

                    tb.addMethod(buildCollectionToIdsMethod(methodName, target));
                }
            }

            tb.addMethod(toEntity.build());
            tb.addMethod(replace.build());
            tb.addMethod(patch.build());
            tb.addMethod(toResponse.build());

            JavaFileWriter.write(JavaFile.builder(pkg, tb.build()).build(), outRoot, props.isOverwrite());
        }
    }

    private MethodSpec buildCollectionToIdsMethod(String name, EntityInfo target) {
        ClassName targetType = ClassName.get(target.entityPackage(), target.entitySimpleName());
        TypeName idType = TypeName.get(target.idType()).box();

        TypeName paramType = ParameterizedTypeName.get(ClassName.get(Collection.class), targetType);
        TypeName returnType = ParameterizedTypeName.get(ClassName.get(List.class), idType);

        String idGetter = "get" + upperFirst(target.idFieldName());

        return MethodSpec.methodBuilder(name)
                .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
                .returns(returnType)
                .addParameter(paramType, "items")
                .beginControlFlow("if (items == null)")
                .addStatement("return null")
                .endControlFlow()
                .addStatement("return items.stream().map(x -> x.$N()).toList()", idGetter)
                .build();
    }

    private String upperFirst(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
