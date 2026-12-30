Deno.serve(async (req) => {
  if (req.method === "HEAD") return new Response(null);
  const path = new URL(req.url).pathname;
  const body = await req.json();
  if (path.endsWith(":countTokens") && body.generateContentRequest) {
    return Response.json({ totalTokens: 500 });
  }
  if (!path.endsWith(":generateContent") || !body.generationConfig) {
    return new Response(null, { status: 400 });
  }
  const text = JSON.stringify({
    intent: "GUIDE",
    guideTopic: "QR",
    answerText: "Mở lịch đặt và chọn mã check-in.",
    evidenceIds: ["guide:QR"],
    patch: {},
  });
  return Response.json({
    modelVersion: "fixture-model-v1",
    usageMetadata: { promptTokenCount: 500, totalTokenCount: 600 },
    candidates: [{ finishReason: "STOP", content: { parts: [{ text }] } }],
  });
});
