package makko.dev.domain.entity;

public class FeatureVector {

    private Integer vectorId;
    private CodeSnippet codeSnippet;
    private Integer dimension;
    private Float value;

    public FeatureVector() {}

    public Integer getVectorId() { return vectorId; }
    public void setVectorId(Integer vectorId) { this.vectorId = vectorId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public Integer getDimension() { return dimension; }
    public void setDimension(Integer dimension) { this.dimension = dimension; }

    public Float getValue() { return value; }
    public void setValue(Float value) { this.value = value; }
}