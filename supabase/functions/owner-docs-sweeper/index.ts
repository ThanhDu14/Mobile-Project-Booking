import { handleOwnerDocsSweeper } from "./handler.ts";

Deno.serve((request) => handleOwnerDocsSweeper(request));
