import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.4";

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  try {
    const webhookSecret = Deno.env.get("VIETQR_WEBHOOK_SECRET") ?? "PLACEHOLDER_VIETQR_WEBHOOK_SECRET";
    const incomingSecret = req.headers.get("x-webhook-secret") ?? req.headers.get("authorization");
    if (!webhookSecret.startsWith("PLACEHOLDER_") && incomingSecret !== webhookSecret) {
      return Response.json({ error: "Unauthorized webhook" }, { status: 401 });
    }

    const body = await req.json();
    const orderCode: string | undefined = body.order_code ?? body.description;
    const paidAmount: number = Number(body.amount ?? 0);

    if (!orderCode) {
      return Response.json({ error: "Missing order_code" }, { status: 400 });
    }

    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    );

    const { data: pendingSub } = await supabase
      .from("subscriptions")
      .select("*")
      .eq("order_code", orderCode)
      .maybeSingle();

    if (!pendingSub) {
      return Response.json({ error: "Order not found" }, { status: 404 });
    }

    if (paidAmount < pendingSub.amount_vnd) {
      return Response.json({ error: "Insufficient payment amount" }, { status: 400 });
    }

    const newExpires = new Date();
    newExpires.setMonth(newExpires.getMonth() + Number(pendingSub.plan_months));

    await supabase
      .from("subscriptions")
      .update({
        status: "ACTIVE",
        expires_at: newExpires.toISOString(),
        updated_at: new Date().toISOString(),
      })
      .eq("id", pendingSub.id);

    await supabase
      .from("devices")
      .update({
        is_first_purchase_claimed: true,
        last_seen_at: new Date().toISOString(),
      })
      .eq("hardware_id", pendingSub.hardware_id);

    return Response.json({ ok: true, hardware_id: pendingSub.hardware_id, expires_at: newExpires.toISOString() });
  } catch (err) {
    return Response.json({ error: String(err) }, { status: 500 });
  }
});
