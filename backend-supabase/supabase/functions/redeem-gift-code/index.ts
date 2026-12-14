import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.4";
import { signLicenseJwt } from "../_shared/jwt.ts";

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  try {
    const { hardware_id, code } = await req.json();
    if (!hardware_id || !code) {
      return Response.json({ error: "Missing hardware_id or code" }, { status: 400 });
    }

    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    );

    const now = new Date();
    // Atomic single-use redemption
    const { data: updatedGift, error: giftErr } = await supabase
      .from("gift_codes")
      .update({
        is_used: true,
        used_by_hardware_id: hardware_id,
        used_at: now.toISOString(),
      })
      .eq("code", String(code).trim())
      .eq("is_used", false)
      .select()
      .maybeSingle();

    if (giftErr || !updatedGift) {
      return Response.json({ error: "Gift code invalid or already used" }, { status: 400 });
    }

    const lifetimeExpires = new Date("2099-12-31T23:59:59Z");

    await supabase.from("devices").upsert({
      hardware_id,
      last_seen_at: now.toISOString(),
    });

    await supabase.from("subscriptions").insert({
      hardware_id,
      status: "LIFETIME_GIFT",
      plan_months: 999,
      expires_at: lifetimeExpires.toISOString(),
    });

    const expMs = lifetimeExpires.getTime();
    const token = await signLicenseJwt({
      hardware_id,
      status: "LIFETIME_GIFT",
      exp: Math.floor(expMs / 1000),
    });

    return Response.json({ token, status: "LIFETIME_GIFT", expiresAtEpochMs: expMs });
  } catch (err) {
    return Response.json({ error: String(err) }, { status: 500 });
  }
});
