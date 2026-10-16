package makko.dev.domain.entity.view;

public class DbHealthView {
    private String metric;
    private String value;

    public DbHealthView() {}

    public String getMetric() { return metric; }
    public void setMetric(String metric) { this.metric = metric; }

    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }
}