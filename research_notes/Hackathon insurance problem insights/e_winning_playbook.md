# Winning a short (3-hour) corporate engineering hackathon: an evidence-backed playbook

Research notes for a 3-hour build judged on working demo, technical complexity, collaboration (team and AI) and creativity (presentation), in a 5-minute demo plus 5-minute Q&A format.

**Method and limits.** WebSearch worked; WebFetch did not. Full-page fetches failed for dev.to, ycombinator.com, zurich.com and guidewire.com because those hosts are outside this session's allowed network, so every finding below comes from search-result summaries, not full pages. Quotes are short phrases as the search tool returned them. Where a summary flagged that its sources disagreed, the conflict is noted. To read the original pages, those hosts must be allowed in the session's network settings. Following the brief, these notes say nothing about the organiser or sponsors of this hackathon. The insurer events below appear only as public examples.

---

## 1. What hackathon judges, especially enterprise and insurer judges, consistently reward or penalise

### Takeaway
Published rubrics from insurers and insurance-software companies keep converging on four or five criteria: (1) does the prototype solve the stated problem, (2) creativity or innovation, (3) technical proficiency or complexity, (4) business value or fit, and (5) presentation. These are usually weighted equally on a 1-5 scale. Judges reward a working, end-to-end demo of the stated problem. They penalise slide-only pitches, demos that fail live, over-engineering and AI that is there for show rather than fit.

### Cited Findings
**Insurer and insurance-software rubrics (2025)**
- Guidewire DEVHack 2025: the official rules PDF lists equally weighted criteria: whether the prototype solves the stated problem, creativity, innovation, technical proficiency, potential usefulness, and presentation. Each is ranked 1-5 by each judge. — [Guidewire DEVHack 2025 rules PDF](https://success.guidewire.com/rs/140-LHX-683/images/2025_Guidewire_DevHack_Virtual_Hackathon-Rules_Guidelines.pdf?version=5)
  - Conflict: the DEVHack programme page instead lists four criteria (effectiveness in solving the stated problem, creativity and innovation, technical proficiency, value to customers) and a 75% judges / 25% audience-vote split. — [Guidewire DEVHack page](https://www.guidewire.com/developers/developer-community/guidewire-devhack)
  - The winners were decided by judges' scores plus 11,921 public votes plus bonus points. — [Guidewire press release via Yahoo Finance](https://finance.yahoo.com/news/guidewire-congratulates-winners-devhack-2025-125500544.html)
- EIS 2025 AI Hackathon (insurance core-systems vendor): judges scored five criteria: strategic fit, execution, innovation, complexity and presentation. The winners were "Guided Configuration Flow" (1st), "EIS OneQuote", an AI quote builder (2nd), and "Claim Adjudication Rule Speeder" (3rd). — [EIS blog, 2025 AI Hackathon](https://www.eisgroup.com/blog/innovation-teamwork-the-2025-eis-ai-hackathon/)
- SBI Life Hack-AI-Thon 2025 (an APAC insurer, India): judges weighed innovation, feasibility, scalability and impact. — [Insurance Business Asia](https://www.insurancebusinessmag.com/asia/news/breaking-news/sbi-life-wraps-up-hackaithon-2025-539967.aspx)

**General rubrics and format**
- No single Devpost rubric exists. Each event sets its own, but a 1-5 scale is common, with criteria often weighted equally. Common criteria are originality, execution, usefulness, functionality, usability and presentation. — [Search summary of Devpost-hosted rules and guides, incl. Unstop](https://unstop.com/blog/how-to-judge-a-hackathon); [GitHub example rubric: technical 40%, idea 30%, design 20%, wow 10%](https://github.com/Global-Travel-Hackathon/Evaluation-Criteria)
- MLH (Major League Hacking) recommends science-fair judging with short slots: about 2 minutes of presentation and demo plus 1 minute of questions. It tells organisers to coach teams to "Show, not Tell". — [MLH Organizer Guide, Judging Plan](https://guide.mlh.io/general-information/judging-and-submissions/judging-plan)
- MLH says a submitted video "should be a demo of their hack, not a presentation." — [MLH Organizer Guide, Judging & Submissions](https://guide.mlh.io/general-information/judging-and-submissions)
- AngelHack: judges see 30 to 100 demos per event and form opinions in the first 30 seconds of each. — [AngelHack, what repeat winners do differently](https://angelhack.com/blog/hackathon-tips-for-winners/)
- An AngelHack judge (Liza Kindred): "We don't want to watch you log in! Have it ready to go." — [AngelHack, 10 demo tips](https://angelhack.com/blog/10-tips-to-help-you-rock-your-next-hackathon-demo/)
- Past AngelHack winners say judges often ask "what did you actually build today?" — [AngelHack-related search summary; Testlio winner write-up](https://www.testlio.com/blog/how-we-won-angelhack-and-you-could-as-well)
- An Amazon developer blog describes a judge watching a team present only slides, with the hack missing from the presentation. — [Amazon Appstore blog: "Hackathon Pitches: Where Great Ideas Go To Die"](https://developer.amazon.com/blogs/post/TxF39QF5TTQF8S/hackathon-pitches-where-great-ideas-go-to-die)
- Technical-complexity scoring: one rubric puts it at 25% and gives the top band to a project that "runs end to end, handles edge cases". Another says judges weigh hard problems solved, sound engineering, and how much of it actually works in the demo. A strong pitch over a demo that failed live "earns high presentation marks but low technical marks." — [AngelHack judging criteria and scorecard](https://angelhack.com/blog/hackathon-judging-criteria/); [mapdevents rubric](https://mapdevents.com/hackathon-judging-criteria/)
- Over-engineering penalty: "overcomplicating your project can detract from its clarity and impact." — [Eventflare judging guide](https://eventflare.io/journal/crafting-effective-hackathon-judging-criteria-a-step-by-step-guide)
- A 2026 sample AI-hackathon rubric warns judges not to give extra credit just because a project uses a more complex AI model. Usefulness outranks model sophistication. — [AI Hackathon 2026 Judge Evaluation Rubric (Studylib)](https://studylib.net/doc/28871340/ai-hackathon-judge-evaluation-rubric)

### Inferences
- The three enterprise rubrics above (Guidewire, EIS, SBI Life) all score whether the build solves the stated problem and its business or strategic fit next to technical criteria. For this brief, the "working demo" criterion most likely means the must-have flow from the problem statement, done fully, not a broader feature set done halfway.
- Equal weighting on a 1-5 scale means a zero in any one criterion is costly. Teams should get every criterion to a 3 before pushing one to a 5. In practice: no crash, at least one clear technical-depth story, visible evidence of collaboration, and one creative hook.
- In the first 30 seconds, judges should see the problem and a running system, not a title slide and a team photo.

### Gaps
- No published judge blog posts or rubrics from APAC insurers (AIA, Prudential, Great Eastern, Etiqa) turned up. Searches returned only industry award lists, not hackathons. Allianz, AXA, Munich Re and Swiss Re hackathon rubrics also did not surface in the searches I ran.
- I could not read the full dev.to post "What judges actually score: notes from a year of hackathon judging" (dev.to/kurbaitaev) because the host was blocked. It may hold first-hand judge observations.

---

## 2. Common failure modes and mitigations

### Takeaway
The failure modes that recur are: a live demo crashing (network, cold start, slow LLM calls), dead time on screen (logins, typing URLs, waiting on agents), empty or placeholder data, scope creep that leaves the core flow unfinished, and a slide-heavy pitch with little product. The standard mitigations are: freeze code before the demo, hard-code or seed the demo path, cache or mock slow and external calls, pre-warm everything, record a backup video, and rehearse switching to it.

### Cited Findings
- AngelHack's winners guide: "lock the code four hours before submission and hardcode the demo path", and record the demo video twice so there is a backup if the live demo fails. — [AngelHack, hackathon tips for winners](https://angelhack.com/blog/hackathon-tips-for-winners/)
- Backup video: record a clean run in advance, save it locally, and "swap in local fixtures for anything that depends on a network call." — [DEV: The hackathon demo that works live: a technical checklist](https://dev.to/pranjulrathour/the-hackathon-demo-that-works-live-a-technical-checklist-4k1)
- Keep a clean 2-minute screen recording of the full happy path on two devices plus a USB drive. Do one full rehearsal where someone unplugs the Wi-Fi mid-demo and the presenter switches to the backup "without breaking rhythm." — [Projectech, Smart India Hackathon preparation guide](https://projectech.in/guides/smart-india-hackathon-preparation-guide/)
- Suggested line for switching: "Let me show you a recorded demo while we fix this"; judges respect composure. — [Reskilll, hackathon demo tips 2026](https://reskilll.com/blogs/hackathon-demo-presentation-tips-pitch-3-minutes-win-2026/)
- "A live demo that crashes with a recording behind it is a good story. A live demo that crashes with nothing behind it is a long silence." — [socia.ae, How to win your first hackathon in 2026](https://socia.ae/blog/how-to-win-your-first-hackathon)
- Placeholder data hurts credibility: "'Test User 1' and 'asdasd' signal an unfinished project even when the code is excellent." Cache or mock slow external APIs, and pre-load and warm up any AI call before you are called. — [Search summary across demo checklists: DEV technical checklist](https://dev.to/pranjulrathour/the-hackathon-demo-that-works-live-a-technical-checklist-4k1); [Reskilll](https://reskilll.com/blogs/hackathon-demo-presentation-tips-pitch-3-minutes-win-2026/)
- Venue Wi-Fi is "the most common single point of failure"; have a mobile hotspot fallback. — [DEV technical checklist](https://dev.to/pranjulrathour/the-hackathon-demo-that-works-live-a-technical-checklist-4k1)
- PostHog: "Common places where you can eliminate dead time include agent responses, long queries, and slow builds." Use a dedicated demo project, and "Bookmark your demo URL — don't type it live." Practise out loud at least once. — [PostHog, 24 tips for giving S-tier demos](https://posthog.com/newsletter/how-to-demo); [PostHog speaker guide](https://posthog.com/handbook/marketing/speaker-guide)
- "Have [the login] ready to go, your three minutes are too short." — [AngelHack, 10 demo tips](https://angelhack.com/blog/10-tips-to-help-you-rock-your-next-hackathon-demo/)
- From an AI-judging guide: ask how the system behaves "when the model is wrong, slow, or unavailable"; distinguish real inference from hard-coded output; be sceptical of accuracy figures quoted without a test set. — [DEV: Judging AI hackathon projects](https://dev.to/pranjulrathour/judging-ai-hackathon-projects-what-to-check-when-every-team-says-we-used-ai-19mb); [Pranjul Rathour, hackathon judging criteria](https://pranjulrathour.scult.in/hackathon-judging-criteria)
- One AngelHack London winning team advises showing a frontend with fake numbers if that is what it takes, since a working demonstration matters more than a complete back end. — [AngelHack search summary / Testlio write-up](https://www.testlio.com/blog/how-we-won-angelhack-and-you-could-as-well)
  - Tension: the AI-judging guide above says judges check for hard-coded output. Faking is riskier when judges probe the repo, as they will when a public repo with commit history is a deliverable.

### Inferences
- With a 3-hour cap, scope creep is the biggest risk. A useful rule: treat the must-have flow named in the problem statement as the only P0, and cut everything else in a pre-agreed order. This repo's CLAUDE.md already encodes a "PRD cut order", which is this mitigation.
- For an event-driven stack (Kafka, outbox, a separate insights service), the live-demo risks are broker start-up time, consumer lag and cold JVMs. Mitigations: start everything before the slot, run a smoke script immediately beforehand, and seed realistic claims (believable names, plates, amounts with currency, deadlines) through a repeatable seed or reset command.
- Any LLM step in the demo path needs a deterministic fallback, such as a cached or recorded response or a feature flag that turns the AI step off, so the must-have flow never depends on a live model call. This also answers the judge question "what happens when the model is slow or wrong?"
- An injected clock (already a hard constraint in this project) is a demo asset. It lets the presenter "fast-forward time" live to show a deadline breach or escalation without waiting, and it is reproducible.

### Gaps
- No quantitative data on how often live demos fail at hackathons was found. Every source is practitioner advice.

---

## 3. Storytelling structures for a 5-minute pitch

### Takeaway
Across sources, the advice is to open on a shared pain or a specific person, often with a number, in the first 15 to 30 seconds. Then walk one linear user journey through the live product, making one memorable point. Treat the demo as a pitch, not a feature tour. In a 5-minute slot, about half the time should be live product, and any extra time should go to the demo and "what's next", not the intro.

### Cited Findings
- AngelHack: most hackathon demos run 2 to 5 minutes (3 is most common). Keep the demo itself to roughly half the runtime, and in a 5-minute slot extend the demo and next steps rather than the introduction. — [AngelHack, 10 demo tips](https://angelhack.com/blog/10-tips-to-help-you-rock-your-next-hackathon-demo/) (the search tool noted the scraped page was partly garbled)
- PostHog: "Pick one main point you want people to remember and make everything else in your demo revolve around it. Treat the demo like a pitch, not a product walkthrough." "Lead with a shared pain point that everyone in the audience understands." — [PostHog, 24 tips for S-tier demos](https://posthog.com/newsletter/how-to-demo)
- Open with a personal story, a statistic or a provocative question; the first 15 seconds matter most. — [Hack'n Jill, why demos win when stories are stronger than features](https://hacknjill.com/hackathons/hackathon-demo-storytelling/); [szeyusim, How I win most hackathons](https://szeyusim.medium.com/how-i-win-most-hackathons-stories-pro-tips-from-a-serial-hacker-1969c6470f92)
- "If you've designed one user journey, your pitch is already written. Present the product through that user's eyes, from the moment they have the problem to the moment it's solved." The same guide suggests about 30 seconds to "meet the user". — [socia.ae, 2026 guide](https://socia.ae/blog/how-to-win-your-first-hackathon)
- A strong demo follows "a single, linear, user-centered path." — [Search summary: dabit3, How to give a killer pitch or hackathon demo (GitHub gist)](https://gist.github.com/dabit3/caef5eee4753dd7d23767bc31e70da28)
- Counterpoint: judges have limited time, so focus on logic and usefulness rather than lengthy storytelling. — [Search summary, storytelling query (source among the results above)](https://slidemodel.com/hackathon-presentation/)
- YC's Demo Day guidance (Geoff Ralston) says the best presentations have clarity and excitement and treat the presentation as a story about what you are building and for whom. Notably, it says demos "seldom work" in modern Demo Day slots, which are about a minute long. — [YC, A Guide to Demo Day Presentations](https://www.ycombinator.com/blog/guide-to-demo-day-pitches/); [Paul Graham, How to Present to Investors](https://paulgraham.com/investors.html)
  - Caveat: YC's no-demo advice is for one-minute investor pitches. It conflicts with hackathon guidance where the demo is scored, as here. Use YC for clarity and story, not for the demo/no-demo decision.
- Keep the spoken pitch, slide and written profile consistent, so all three repeat the same one-line description. — [YC Demo Day guide](https://www.ycombinator.com/blog/guide-to-demo-day-pitches/)
- PostHog's sales handbook warns against using a slide deck with an engineering audience. — [PostHog new-business sales handbook](https://posthog.com/handbook/growth/sales/new-sales)

### Inferences
- A 5-minute plan mapped to the suggested outline:
  - 0:00-0:30: a person and a number. For example, a motorist whose claim stalled because nobody knew who owed the next action.
  - 0:30-3:00: live must-have flow, as one linear journey. Pre-logged-in tabs, bookmarked URLs, seeded data.
  - 3:00-4:15: architecture, tests and security on one diagram slide, with each box tied to a claim judges can check in the repo.
  - 4:15-5:00: who did what, and the single AI-override story.
  - Hand Q&A the depth.
- "One memorable visual": for a "who owes what, to whom, by when" platform, the natural candidate is a live obligations timeline or state diagram that changes colour as the injected clock is advanced past a deadline. That is the "aha" moment, and it should land before minute 2.
- The 5-minute Q&A is where technical complexity is mostly earned or lost. Prepare short answers for: why an outbox, what happens on a duplicate event, how authorisation is enforced, how money and currency are handled, what the AI got wrong.

### Gaps
- I found no source on "open with a person and a number" written specifically for insurance or claims demos. The structure comes from general pitch advice.
- The full PostHog 24-tip list and the YC guide could not be fetched (blocked hosts). Only search summaries were available.

---

## 4. Showing "collaboration with AI" convincingly in 2026

### Takeaway
Hackathon rules in 2026 converge on mandatory disclosure of AI tools and the human contribution, plus a ban on submissions "predominantly generated by AI". Some events treat learning logs or agent run traces as judging evidence. The convincing signal is evidence of human judgment over the AI: a journal of asks, results and rulings, a specific case where a human caught and overrode an AI mistake (with the commit or test that proves it), and AI-run review or tests that humans adjudicated. Industry data supports this framing, since developers broadly use AI but distrust its code.

### Cited Findings
- SerpApi India Hackathon 2026: participants "must briefly name any AI tools used and describe how they contributed. AI use does not affect judging." — [SerpApi India Hackathon 2026 rules](https://serpapi.github.io/serpapi-india-hackathon-2026/rules.html)
- University of Sydney hackathon 2026: AI is allowed as a tool, but "any submission found to be predominantly generated by AI will be disqualified." Teams must state the AI tools used and how they contributed. — [USyd Hackathon 2026 T&Cs and AI policy](https://hack-eng.sydney.edu.au/wp-content/uploads/2026/07/Hackathon-2026-TC-of-Competition-and-AI_updated.pdf)
- Legal Hackathon rulebook: "AI generated material must not be presented as original team work without meaningful human contribution." — [Legal Hackathon rulebook](https://www.legal-hackathon.tech/rulebook)
- Agentware AI Agent Hackathon (Nov 2026) uses agent run traces as evidence of human oversight. — [Agentware](https://www.agentwarehack.com/)
- One team's GitHub issue says its competition's rules require the write-up to name AI coding tools, and that the learning log is a judging input. This is the team's own reading, not an official rule text. — [GitHub issue, aws_firstcommit_hackathon #13](https://github.com/dhruvh6/aws_firstcommit_hackathon/issues/13)
- For AI judging, appropriateness beats volume: a project that uses AI for one narrow step and plain code for the rest can be among the best. — [DEV: Judging AI hackathon projects](https://dev.to/pranjulrathour/judging-ai-hackathon-projects-what-to-check-when-every-team-says-we-used-ai-19mb)
- DORA 2025 State of AI-assisted Software Development (nearly 5,000 respondents): 90% use AI at work, but 30% report little or no trust in AI-generated code. The report calls AI an "amplifier" of existing team strengths and weaknesses. — [Google blog, DORA 2025](https://blog.google/technology/developers/dora-report-2025/); [InfoQ summary](https://www.infoq.com/news/2025/09/dora-state-of-ai-in-dev-2025); [DORA 2025 PDF](https://services.google.com/fh/files/misc/2025_state_of_ai_assisted_software_development.pdf)
  - Conflict: reliance figures differ across Google's materials (65% "heavily rely" in the blog vs 95% "rely" in the PDF summary). Splunk's review says AI adoption correlates with higher instability, meaning more change failures and rework. — [Splunk review of DORA 2025](https://www.splunk.com/en-us/blog/learn/state-of-devops.html)
- Zurich's 2025 Hyper Challenge winner Clara (travel claims) was described as reducing manual effort "while keeping human experts in control of key decisions". Human-in-control is part of how insurers frame winning AI work. — [Zurich Innovation Championship 2025 coverage, Insurance Edge](https://insurance-edge.net/2025/10/20/zurich-innovation-championship-ai-is-in-the-driving-seat/); [Zurich media release, 17 Oct 2025](https://www.zurich.com/-/media-assets/project/zurich/dotcom/media/news-releases/2025/docs/2025-1017-01.pdf)

### Inferences
- The DORA trust gap means "we caught the AI being wrong, and here is the failing test" is more persuasive to engineering judges than "AI wrote 80% of our code."
- Concrete artefacts a judge can check in under a minute:
  - An `AI_JOURNAL.md` with timestamped ask, result and ruling entries that keeps AI mistakes in. This repo's CLAUDE.md already requires this.
  - A rulings inbox, where review findings filed by AI reviewer agents are each backed by a failing test and ruled on by a human.
  - Commits whose messages reference the ruling.
  - One override told as a story: what the AI proposed, why it was wrong (for example, adding two currencies, using wall-clock time instead of the injected clock, or writing the claim change without the outbox row in the same transaction), the test that proved it, and the fix commit.
- "Who did what" lands best as a short table: human decisions versus delegated AI work, with the review gate between them. Several 2026 rules ask exactly this ("name the tools and how they contributed").
- Avoid any presentation that suggests the AI built the whole thing. At least one 2026 event disqualifies "predominantly AI-generated" submissions, so judges may be primed to probe this.

### Gaps
- I found no published winner write-up from 2024-2026 that names an "AI override story" as a deciding factor. The recommendation rests on rule texts, judging guides and DORA trust data, not on judge testimony.

---

## 5. Signalling technical depth in 3 hours without over-building

### Takeaway
Rubrics define top-band technical complexity as "runs end to end, handles edge cases" with sound, explainable choices. They penalise over-complication and reward fit over the fanciest tech. The cheapest credible depth signals are a few hard, well-tested invariants shown live or in tests (a state machine, a rule engine with table-driven tests, transactional consistency, authorisation), not breadth of features.

### Cited Findings
- Top band = project "runs end to end, handles edge cases"; judges weigh hard problems solved, sound engineering, and how much actually works in the demo. — [AngelHack judging criteria](https://angelhack.com/blog/hackathon-judging-criteria/); [mapdevents rubric](https://mapdevents.com/hackathon-judging-criteria/)
- Judges look at whether the tools, data and integrations chosen make sense for the problem, at maintainability, and at how edge cases are handled. — [Hackathon Party, what judges look for](https://www.hackathonparty.com/blog/the-submission-process-what-judges-look-for-in-hackathon-projects)
- Over-complication detracts from clarity and impact. — [Eventflare](https://eventflare.io/journal/crafting-effective-hackathon-judging-criteria-a-step-by-step-guide)
- No extra credit just for a more complex AI model. — [AI Hackathon 2026 rubric (Studylib)](https://studylib.net/doc/28871340/ai-hackathon-judge-evaluation-rubric)
- For AI components, judges are advised to check for a test set behind any accuracy claim and for behaviour on failure. — [DEV: Judging AI hackathon projects](https://dev.to/pranjulrathour/judging-ai-hackathon-projects-what-to-check-when-every-team-says-we-used-ai-19mb)
- Insurance hackathon winners lean towards rules and decision support in the claims workflow, for example EIS 2025's third-place "Claim Adjudication Rule Speeder" and Zurich 2025's "ZuriFault", which accelerates motor liability decisions. — [EIS blog 2025](https://www.eisgroup.com/blog/innovation-teamwork-the-2025-eis-ai-hackathon/); [Insurance Business Asia on Zurich](https://www.insurancebusinessmag.com/asia/news/technology/zurich-backs-next-wave-of-insurtech-talent-in-global-innovation-drive-553498.aspx)

### Inferences
None of the hackathon sources talk about tests. Judges reward robustness, and tests are the cheapest proof of it, so the points below are my reasoning, not something the sources say.
- **State machine for claim lifecycle.** Show the allowed-transition table and one test proving an illegal transition is rejected. It is easy to explain in 10 seconds and easy to defend in Q&A.
- **Rule engine for obligations (who owes what, by when, under which rule).** Use table-driven tests whose rows read like the business rules. A property-based test with an invariant (for example, "a deadline is never earlier than its trigger event", or "money never sums across currencies") is a strong signal per line of code.
- **Consistency.** A single test showing that the claim change, audit row and outbox row commit or roll back together (already a hard constraint here) is a depth story most teams will not have.
- **Security.** Show one server-side authorisation denial live (wrong role, owner or market returns 403) and name the input validation. If any LLM reads claim documents or notes, say how prompt injection is contained. For example, the model output is advisory and goes through the same validated command path, and the model has no direct write tools.
- **Performance proof.** A one-line measured number (for example, p95 of the main endpoint under a small load) beats adjectives. Only include it if measured. Do not invent one.
- **Tests on the architecture slide.** Show the test count and the CI badge on the architecture slide. Judges can then check them in the public repo, which is a deliverable.

### Gaps
- No source specifically says hackathon judges reward property-based tests, state machines or outbox patterns. These are inferences from the "edge cases / robustness / explainable choices" language in rubrics.
- No insurer-specific guidance on security expectations in hackathon judging was found.

---

## 6. Creative twists that made ordinary insurance hackathon projects stand out

### Takeaway
Recent insurance hackathon winners stand out by reframing the customer or the trigger, not through exotic tech. Examples: cover for an underserved segment (gig workers), paying disaster victims without a claim being filed, decision speed for adjusters, and checking a policy against an expert standard. The creative hook is usually one reframed sentence plus a visible before-and-after.

### Cited Findings
- Guidewire DEVHack 2025, 1st place, PwC "GigGuards" (India): AI-powered, affordable insurance for gig workers covering medical, income-loss and vehicle protection. — [Guidewire press release (Yahoo Finance)](https://finance.yahoo.com/news/guidewire-congratulates-winners-devhack-2025-125500544.html); [Guidewire DEVHack 2025 blog](https://www.guidewire.com/resources/blog/developers/inside-guidewire-devhack-2025---winning-teams-big-ideas-and-a-surge-in-participation)
- DEVHack 2025 honourable mention, NEC "Quick Relief Pay" (Japan): pays disaster victims without requiring a claim to be filed, cutting processing from weeks to hours according to the source. — [Guidewire, Honorable Mentions for DEVHack 2025](https://www.guidewire.com/en/resources/blog/developers/honorable-mentions-for-devhack-2025) (search snippet only; a second search did not re-surface the name, so verify before quoting)
- DEVHack 2025: 2nd place EY "Green Guardians"; 3rd place Hexaware "Change Makers", a mobility insurance solution. — [Guidewire press release](https://guidewire.gcs-web.com/news-releases/news-release-details/guidewire-congratulates-winners-devhack-2025-virtual-hackathon)
- Zurich Agentic AI Hyper Challenge 2025 (1,000+ participants, 40 countries): five winners, including AgentricAI's "Clara" (travel claims with humans in control), the in-house "ZuriFault" (faster motor liability decisions), Interloom, Wangari Global's "Etio" and WordLift. — [Insurance Business Asia](https://www.insurancebusinessmag.com/asia/news/technology/zurich-backs-next-wave-of-insurtech-talent-in-global-innovation-drive-553498.aspx); [EuropaWire release](https://news.europawire.eu/zurich-insurance-group-unveils-winners-of-its-2025-innovation-championship-at-the-inaugural-zurich-innovation-festival/eu-press-release/2025/10/17/11/37/54/163899/)
  - Caveat: a third-party GitHub case-study note says Clara has no published volume, processing-time or accuracy metrics and no confirmed production status. — [GitHub PR, mycroft #66](https://github.com/nikbearbrown/mycroft/pull/66)
- A Zurich Hyper Challenge 2026 page lists a Singapore-linked winner, "Mythenqu-AI", an AI claims assistant making claims handling "clearer, faster and more proactive". — [Zurich Hyper Challenge 2026 winners](https://www.zurich.com/campaigns/zic/hyper-challenge-2026) (search snippet only; the page could not be fetched)
- EIS 2024: 1st place "Smart Quote Generator", which builds competitive quotes from competitor policy documents (26 teams, 135+ participants). — [EIS Hackathon 2024](https://www.eisgroup.com/2025/01/28/eis-hackathon-2024-pushing-boundaries-with-ai-and-innovation/)
- Newfront 2024: 1st place assesses a client's policy against expert-recommended standard coverage specifications. — [Newfront 2024 Hackathon](https://www.newfront.com/blog/newfront-2024-hackathon-client-first-ai-forward)

### Inferences
- The recurring creative move is to change who the system serves or what triggers it. Examples: claimants who never have to file, gig workers who are normally uninsured, and adjusters who get a decision in minutes. For a motor and property claims build, an analogous twist is to make the obligation itself the visible object rather than the claim: a "who owes the next move" board, with the injected clock fast-forwarded live to show an overdue promise escalating.
- Insurer framing favours "faster and clearer, with humans in control" over "fully automated". A creative AI element should be advisory, for example a plain-language explanation of which rule set this deadline, rather than autonomous.
- Avoid a twist that needs a live external service in the demo path. See section 2.

### Gaps
- No 2023-2026 winner write-ups from Allianz, AXA, Munich Re, Swiss Re, Prudential, AIA, Etiqa or Great Eastern hackathons surfaced. Searches for APAC insurer hackathons returned only award lists (for example, HR Vendors of the Year and Insurance Asia Awards), which are not hackathons.
- No 2024 hackathon winner focused on first notice of loss (FNOL) was found. FNOL appeared only as an entry at a 2017 Zurich hackathon, with no evidence it won.
- None of the winner sources say how judges weighed creativity against technical depth for these specific winners.
