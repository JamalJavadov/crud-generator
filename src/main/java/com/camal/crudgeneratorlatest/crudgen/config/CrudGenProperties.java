package com.camal.crudgeneratorlatest.crudgen.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "crudgen")
public class CrudGenProperties {

    private String entityPackage;
    private String basePackage;
    private String outputDir = "./generated-src/main/java";
    private boolean overwrite = true;
    private boolean exitAfterGenerate = true;


    private Generate generate = new Generate();

    public static class Generate {
        private boolean repository = true;
        private boolean service = true;
        private boolean controller = true;
        private boolean supportFiles = true;
        // Generate inner class-ının içində
        private boolean dto = true;
        private boolean mapper = true;

        public boolean isDto() { return dto; }
        public void setDto(boolean dto) { this.dto = dto; }

        public boolean isMapper() { return mapper; }
        public void setMapper(boolean mapper) { this.mapper = mapper; }


        public boolean isRepository() { return repository; }
        public void setRepository(boolean repository) { this.repository = repository; }

        public boolean isService() { return service; }
        public void setService(boolean service) { this.service = service; }

        public boolean isController() { return controller; }
        public void setController(boolean controller) { this.controller = controller; }

        public boolean isSupportFiles() { return supportFiles; }
        public void setSupportFiles(boolean supportFiles) { this.supportFiles = supportFiles; }
    }

    public String getEntityPackage() { return entityPackage; }
    public void setEntityPackage(String entityPackage) { this.entityPackage = entityPackage; }

    public String getBasePackage() { return basePackage; }
    public void setBasePackage(String basePackage) { this.basePackage = basePackage; }

    public String getOutputDir() { return outputDir; }
    public void setOutputDir(String outputDir) { this.outputDir = outputDir; }

    public boolean isOverwrite() { return overwrite; }
    public void setOverwrite(boolean overwrite) { this.overwrite = overwrite; }

    public boolean isExitAfterGenerate() { return exitAfterGenerate; }
    public void setExitAfterGenerate(boolean exitAfterGenerate) { this.exitAfterGenerate = exitAfterGenerate; }

    public Generate getGenerate() { return generate; }
    public void setGenerate(Generate generate) { this.generate = generate; }
}
