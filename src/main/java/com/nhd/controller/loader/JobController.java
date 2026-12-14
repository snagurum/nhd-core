package com.nhd.controller.loader;

import com.nhd.batch.BspRunnerPlaywright;
import com.nhd.batch.DspRunner;
import com.nhd.batch.HolidayRunner;
import com.nhd.batch.TickerRunner;
import com.nhd.models.loader.JobStatus;
import com.nhd.service.loader.AuditService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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
			.append("/core/ld/runJob/bspTicker                       Run BSP Ticker job (tickerBatch: 1=A-H, 2=I-P, 3=Q-Z)").append("\n")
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
	public void runBspTickerJob(@RequestParam Optional<Integer> stocksPerRun,
			@RequestParam Optional<Integer> tickerBatch) {
		String tickerPattern = switch (tickerBatch.orElse(0)) {
			case 1 -> "^[A-H]";
			case 2 -> "^[I-P]";
			case 3 -> "^[Q-Z]";
			default -> {
				if (tickerBatch.isPresent()) {
					throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "tickerBatch must be 1, 2, or 3");
				}
				yield null;
			}
		};
		log.info("Manual Playwright BSP job requested (stock limit override: {}, ticker group: {})",
			stocksPerRun.orElse(null), tickerBatch.orElse(null));
		bspRunnerPlaywright.runJob(stocksPerRun.orElse(null), tickerPattern);
	}

	@GetMapping("/runJob/holiday")
	public void runHolidayJob(){
		holidayRunner.runJob();
	}
}
