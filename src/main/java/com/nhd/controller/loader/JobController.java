package com.nhd.controller.loader;

import com.nhd.batch.BspRunnerPlaywright;
import com.nhd.batch.DspRunner;
import com.nhd.batch.HolidayRunner;
import com.nhd.batch.TickerRunner;
import com.nhd.models.loader.JobStatus;
import com.nhd.service.loader.AuditService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Optional;


@RestController
@RequestMapping("/ld")
@AllArgsConstructor
@Slf4j
public class JobController {

	DspRunner dspTickerRunner;

	BspRunnerPlaywright bspRunnerPlaywright;

	TickerRunner tickerRunner;

	HolidayRunner holidayRunner;

	AuditService auditService;

	@GetMapping("/tjs")
	public List<JobStatus> index() {
		return auditService.getTodaysJobStatus();
	}

	@GetMapping("/help")
	public String help(){
		StringBuilder message = new StringBuilder();
		message
			.append("/core/ld/help                                   help message" ).append("\n")
			.append("/core/ld/tjs                                    Today's Job Status ").append("\n")
			.append("/core/ld/runJob/ticker                          Run Ticker job").append("\n")
			.append("/core/ld/runJob/dspTicker                       Run DSP Ticker job").append("\n")
			.append("/core/ld/runJob/bspTicker                       Run BSP Ticker job").append("\n")
			.append("/core/ld/bsp?ticker=INFY&fromDate=2024-11-18    GET BSP Ticker Data").append("\n")
			.append("/core/ld/dsp?ticker=INFY&fromDate=2024-11-18    GET DSP Ticker Data").append("\n")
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
	public void runBspTickerJob(@RequestParam Optional<Integer> stocksPerRun) {
		log.info("Manual Playwright BSP job requested (stock limit override: {})",
			stocksPerRun.map(String::valueOf).orElse("none"));
		stocksPerRun.ifPresentOrElse(bspRunnerPlaywright::runJob, bspRunnerPlaywright::runJob);
	}

	@GetMapping("/runJob/holiday")
	public void runHolidayJob(){
		holidayRunner.runJob();
	}
}
