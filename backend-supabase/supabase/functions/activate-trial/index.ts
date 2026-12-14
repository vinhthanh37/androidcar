import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.4";
import { signLicenseJwt } from "../_shared/jwt.ts";

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  try {
    const { hardware_id } = await req.json();
    if (!hardware_id || typeof hardware_id !== "string") {
      return Response.json({ error: "Missing hardware_id" }, { status: 400 });
    }

    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    );

    const { data: existingDevice } = await supabase
      .from("devices")
      .select("*")
      .eq("hardware_id", hardware_id)
      .maybeSingle();

    if (existingDevice?.trial_activated) {
      const { data: sub } = await supabase
        .from("subscriptions")
        .select("*")
        .eq("hardware_id", hardware_id)
        .order("expires_at", { ascending: false })
        .limit(1)
        .maybeSingle();

      if (!sub) {
        return Response.json({ error: "Trial already used" }, { status: 403 });
      }
      const expMs = new Date(sub.expires_at).getTime();
      const token = await signLicenseJwt({
        hardware_id,
        status: sub.status,
        exp: Math.floor(expMs / 1000),
      });
      return Response.json({ token, status: sub.status, expiresAtEpochMs: expMs });
    }

    const now = new Date();
    const trialExpires = new Date(now.getTime() + 14 * 24 * 60 * 60 * 1000);

    await supabase.from("devices").upsert({
      hardware_id,
      trial_activated: true,
      last_seen_at: now.toISOString(),
    });

    await supabase.from("subscriptions").insert({
      hardware_id,
      status: "TRIAL",
      plan_months: 0,
      expires_at: trialExpires.toISOString(),
    });

    const expMs = trialExpires.getTime();
    const token = await signLicenseJwt({
      hardware_id,
      status: "TRIAL",
      exp: Math.floor(expMs / 1000),
    });

    return Response.json({ token, status: "TRIAL", expiresAtEpochMs: expMs });
  } catch (err) {
    return Response.json({ error: String(err) }, { status: 500 });
  }
});
