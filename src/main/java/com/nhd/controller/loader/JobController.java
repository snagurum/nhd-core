package com.nhd.controller.loader;

import com.nhd.batch.BspRunner;
import com.nhd.batch.DspRunner;
import com.nhd.batch.HolidayRunner;
import com.nhd.batch.TickerRunner;
import com.nhd.config.loader.LoaderCrawlerProperties;
import com.nhd.models.loader.JobStatus;
import com.nhd.models.loader.Stock;
import com.nhd.service.loader.AuditService;
import com.nhd.service.loader.StockDateProjection;
import com.web.crawler.Bot;
import com.web.crawler.BotUtil;
import com.web.crawler.PageLoadException;

import lombok.AllArgsConstructor;

import org.apache.commons.lang3.SerializationUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.projection.ProjectionFactory;
import org.springframework.data.projection.SpelAwareProxyProjectionFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.Constructor;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;


@RestController
@RequestMapping("/loader")
@AllArgsConstructor 
public class JobController {

	private static final Logger log = LoggerFactory.getLogger(JobController.class);

	DspRunner dspTickerRunner;

	BspRunner bspTickerRunner;

	TickerRunner tickerRunner;

	HolidayRunner holidayRunner;

	AuditService auditService;

	LoaderCrawlerProperties crawlerProperties;

	@GetMapping("/tjs")
	public List<JobStatus> index() {
		return auditService.getTodaysJobStatus();
	}

	@GetMapping("/help")
	public String help(){
		StringBuilder message = new StringBuilder();
		message
			.append("/core/loader/help                                   help message" ).append("\n")
			.append("/core/loader/tjs                                    Today's Job Status ").append("\n")
			.append("/core/loader/runJob/ticker                          Run Ticker job").append("\n")
			.append("/core/loader/runJob/dspTicker                       Run DSP Ticker job").append("\n")
			.append("/core/loader/runJob/bspTicker                       Run BSP Ticker job").append("\n")
			.append("/core/loader/bsp?ticker=INFY&fromDate=2024-11-18    GET BSP Ticker Data").append("\n")
			.append("/core/loader/dsp?ticker=INFY&fromDate=2024-11-18    GET DSP Ticker Data").append("\n")
			.append("/core/loader/test/bsp?ticker=INFY&dol=2024-11-18    test BSP Ticker job").append("\n")
			.append("/core/loader/test/dsp?ticker=INFY                   test DSP Ticker job").append("\n")
		;
		return message.toString();
	}

	@GetMapping("/runJob/ticker")
	public void runTickerJob(){
		tickerRunner.runJob();
	}

	@GetMapping("/runJob/dspTicker")
	public void runDspTickerJob(){
		dspTickerRunner.runJob();
	}

	@GetMapping("/runJob/bspTicker")
	public void runBspTickerJob( @RequestParam Optional<Integer> stocksPerRun){
		if(stocksPerRun.isPresent())
			bspTickerRunner.runJob0(stocksPerRun.get());
		else bspTickerRunner.runJob();
	}

	@GetMapping("/runJob/holiday")
	public void runHolidayJob(){
		holidayRunner.runJob();
	}

	@GetMapping("/test/dsp")
	public String dspTest(@RequestParam Optional<String> ticker) throws PageLoadException, IOException, InterruptedException {
		Stock stock = new Stock();
		if(!ticker.isPresent()) {
			stock.setTicker("INFY");
		}else{
			stock.setTicker(ticker.get());
		}
		Bot DSP_BOT;
		Yaml yaml = new Yaml(new Constructor(Bot.class, new LoaderOptions()));
		InputStream inputStream = DspRunner.class.getClassLoader().getResourceAsStream("yamlConfigs/dsp.yaml");
		DSP_BOT = yaml.load(inputStream);

		Bot dspBot = SerializationUtils.clone(DSP_BOT);
		Map<String, String> gParam = new HashMap<>(Map.of("$gParam1$", stock.getTicker()));
		BotUtil botUtil = new BotUtil(dspBot, gParam, crawlerProperties);
		botUtil.process(); 

		return dspBot.getPages().get(2).getResponseData();
	}

	@GetMapping("/test/bsp")
	public String bulkTest(@RequestParam Optional<String> ticker, @RequestParam Optional<String> dol, @RequestParam Optional<String> series) throws PageLoadException, IOException, InterruptedException {
		ProjectionFactory factory = new SpelAwareProxyProjectionFactory();
		String tickerName = ticker.orElse("5PAISA");
		String fromDate = dol.orElse("2010-11-23");

		Map<String, Object> data = new HashMap<>();
		data.put("ticker", tickerName);
		data.put("latestDate", LocalDate.parse(fromDate));

		StockDateProjection mockProjection = factory.createProjection(StockDateProjection.class, data);

		Bot bot  = bspTickerRunner.runJob0(mockProjection);
		return bot.getPages().toString();
	}

}
