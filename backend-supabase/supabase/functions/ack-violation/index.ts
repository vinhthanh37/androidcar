import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.4";

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  try {
    const { hardware_id, violation_ids } = await req.json();
    if (!hardware_id || !Array.isArray(violation_ids) || violation_ids.length === 0) {
      return Response.json({ error: "Missing hardware_id or violation_ids" }, { status: 400 });
    }

    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    );

    const { error } = await supabase
      .from("traffic_violations")
      .update({ is_notified: true })
      .eq("hardware_id", hardware_id)
      .in("id", violation_ids);

    if (error) {
      return Response.json({ error: error.message }, { status: 500 });
    }

    return Response.json({ ok: true, acknowledged_count: violation_ids.length });
  } catch (err) {
    return Response.json({ error: String(err) }, { status: 500 });
  }
});
