import { handleDailyStats } from "./handler.ts";

Deno.serve((request) => handleDailyStats(request));
