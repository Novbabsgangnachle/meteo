package meteo.viz;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import meteo.analytics.AnalyticsService.CityComparison;
import meteo.analytics.AnalyticsService.MonthlyTemperature;
import meteo.analytics.AnalyticsService.YearlyMean;
import meteo.model.DailyObservation;
import meteo.model.Forecast;
import org.jfree.chart.ChartUtils;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.LineAndShapeRenderer;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.time.Day;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;

public final class Charts {

    private static final String[] MONTHS = {
            "Янв", "Фев", "Мар", "Апр", "Май", "Июн",
            "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек"};
    private static final int WIDTH = 900;
    private static final int HEIGHT = 460;
    private static final Font TITLE_FONT = new Font("SansSerif", Font.BOLD, 16);
    private static final Font LABEL_FONT = new Font("SansSerif", Font.PLAIN, 12);

    public byte[] monthlyTemperature(String title, List<MonthlyTemperature> data) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (MonthlyTemperature m : data) {
            String month = MONTHS[m.month() - 1];
            if (m.mean() != null) {
                dataset.addValue(m.mean(), "Средняя", month);
            }
            if (m.min() != null) {
                dataset.addValue(m.min(), "Минимум", month);
            }
            if (m.max() != null) {
                dataset.addValue(m.max(), "Максимум", month);
            }
        }
        JFreeChart chart = org.jfree.chart.ChartFactory.createLineChart(
                title, "Месяц", "Температура, °C", dataset, PlotOrientation.VERTICAL, true, false, false);
        styleCategory(chart);
        return render(chart);
    }

    public byte[] yearlyTrend(String title, Map<String, List<YearlyMean>> seriesByCity) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (Map.Entry<String, List<YearlyMean>> entry : seriesByCity.entrySet()) {
            for (YearlyMean ym : entry.getValue()) {
                dataset.addValue(ym.meanTemperature(), entry.getKey(), String.valueOf(ym.year()));
            }
        }
        JFreeChart chart = org.jfree.chart.ChartFactory.createLineChart(
                title, "Год", "Средняя температура, °C", dataset, PlotOrientation.VERTICAL, true, false, false);
        styleCategory(chart);
        return render(chart);
    }

    public byte[] cityComparisonTemperature(String title, List<CityComparison> data) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (CityComparison c : data) {
            if (c.avgTemp() != null) {
                dataset.addValue(c.avgTemp(), "Средняя температура", c.cityName());
            }
        }
        JFreeChart chart = org.jfree.chart.ChartFactory.createBarChart(
                title, "Город", "Температура, °C", dataset, PlotOrientation.VERTICAL, false, false, false);
        styleBar(chart);
        return render(chart);
    }

    public byte[] monthlyPrecipitation(String title, Map<String, double[]> monthlyByCity) {
        DefaultCategoryDataset dataset = new DefaultCategoryDataset();
        for (Map.Entry<String, double[]> entry : monthlyByCity.entrySet()) {
            double[] values = entry.getValue();
            for (int month = 0; month < 12; month++) {
                dataset.addValue(values[month], entry.getKey(), MONTHS[month]);
            }
        }
        JFreeChart chart = org.jfree.chart.ChartFactory.createBarChart(
                title, "Месяц", "Осадки, мм", dataset, PlotOrientation.VERTICAL, true, false, false);
        styleBar(chart);
        return render(chart);
    }

    public byte[] forecastChart(String title, List<DailyObservation> history, List<Forecast> forecast) {
        TimeSeries historySeries = new TimeSeries("Факт");
        for (DailyObservation o : history) {
            if (o.tempMean() != null) {
                historySeries.add(day(o.date()), o.tempMean());
            }
        }
        TimeSeries predicted = new TimeSeries("Прогноз");
        TimeSeries lower = new TimeSeries("Нижняя граница");
        TimeSeries upper = new TimeSeries("Верхняя граница");
        for (Forecast f : forecast) {
            predicted.add(day(f.targetDate()), f.predicted());
            lower.add(day(f.targetDate()), f.lowerBound());
            upper.add(day(f.targetDate()), f.upperBound());
        }
        TimeSeriesCollection dataset = new TimeSeriesCollection();
        dataset.addSeries(historySeries);
        dataset.addSeries(predicted);
        dataset.addSeries(lower);
        dataset.addSeries(upper);

        JFreeChart chart = org.jfree.chart.ChartFactory.createTimeSeriesChart(
                title, "Дата", "Температура, °C", dataset, true, false, false);
        styleTime(chart);
        return render(chart);
    }

    private Day day(LocalDate date) {
        return new Day(date.getDayOfMonth(), date.getMonthValue(), date.getYear());
    }

    private void styleCategory(JFreeChart chart) {
        chart.getTitle().setFont(TITLE_FONT);
        chart.setBackgroundPaint(Color.WHITE);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(new Color(245, 245, 245));
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
        CategoryAxis domain = plot.getDomainAxis();
        domain.setLabelFont(LABEL_FONT);
        domain.setTickLabelFont(LABEL_FONT);
        plot.getRangeAxis().setLabelFont(LABEL_FONT);
        plot.getRangeAxis().setTickLabelFont(LABEL_FONT);
        if (plot.getRenderer() instanceof LineAndShapeRenderer renderer) {
            renderer.setDefaultStroke(new BasicStroke(2.0f));
            renderer.setAutoPopulateSeriesStroke(false);
        }
        if (chart.getLegend() != null) {
            chart.getLegend().setItemFont(LABEL_FONT);
        }
    }

    private void styleBar(JFreeChart chart) {
        chart.getTitle().setFont(TITLE_FONT);
        chart.setBackgroundPaint(Color.WHITE);
        CategoryPlot plot = chart.getCategoryPlot();
        plot.setBackgroundPaint(new Color(245, 245, 245));
        plot.getDomainAxis().setLabelFont(LABEL_FONT);
        plot.getDomainAxis().setTickLabelFont(LABEL_FONT);
        plot.getRangeAxis().setLabelFont(LABEL_FONT);
        plot.getRangeAxis().setTickLabelFont(LABEL_FONT);
        if (plot.getRenderer() instanceof BarRenderer renderer) {
            renderer.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter());
        }
        if (chart.getLegend() != null) {
            chart.getLegend().setItemFont(LABEL_FONT);
        }
    }

    private void styleTime(JFreeChart chart) {
        chart.getTitle().setFont(TITLE_FONT);
        chart.setBackgroundPaint(Color.WHITE);
        XYPlot plot = chart.getXYPlot();
        plot.setBackgroundPaint(new Color(245, 245, 245));
        plot.setRangeGridlinePaint(Color.LIGHT_GRAY);
        plot.getDomainAxis().setLabelFont(LABEL_FONT);
        plot.getDomainAxis().setTickLabelFont(LABEL_FONT);
        plot.getRangeAxis().setLabelFont(LABEL_FONT);
        plot.getRangeAxis().setTickLabelFont(LABEL_FONT);
        if (plot.getDomainAxis() instanceof NumberAxis numberAxis) {
            numberAxis.setAutoRangeIncludesZero(false);
        }
        if (plot.getRenderer() instanceof XYLineAndShapeRenderer renderer) {
            renderer.setDefaultShapesVisible(false);
            renderer.setDefaultStroke(new BasicStroke(1.8f));
            renderer.setAutoPopulateSeriesStroke(false);
        }
        if (chart.getLegend() != null) {
            chart.getLegend().setItemFont(LABEL_FONT);
        }
    }

    private byte[] render(JFreeChart chart) {
        BufferedImage image = chart.createBufferedImage(WIDTH, HEIGHT);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ChartUtils.writeBufferedImageAsPNG(out, image);
            return out.toByteArray();
        } catch (IOException e) {
            throw new VizException("Не удалось отрисовать график: " + chart.getTitle().getText(), e);
        }
    }
}
