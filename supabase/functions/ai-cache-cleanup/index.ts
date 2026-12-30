import { handleCleanup } from "./handler.ts";
Deno.serve((req) => handleCleanup(req));
