package com.paymatch.api;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** The website is one page that draws every screen, so each screen's address returns that page. */
@Controller
class WebsiteController {

	@GetMapping({ "/overview", "/import", "/review", "/invoices", "/history" })
	String screen() {
		return "forward:/index.html";
	}

}
