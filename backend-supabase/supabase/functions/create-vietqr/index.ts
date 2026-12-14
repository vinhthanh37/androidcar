import { serve } from "https://deno.land/std@0.224.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.45.4";

const PLAN_PRICES_VND: Record<number, number> = {
  1: 49_000,
  6: 249_000,
  12: 449_000,
};

serve(async (req) => {
  if (req.method !== "POST") {
    return new Response("Method Not Allowed", { status: 405 });
  }

  try {
    const { hardware_id, months } = await req.json();
    if (!hardware_id || !PLAN_PRICES_VND[months]) {
      return Response.json({ error: "Invalid hardware_id or plan months (1, 6, 12)" }, { status: 400 });
    }

    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
    );

    const { data: device } = await supabase
      .from("devices")
      .select("is_first_purchase_claimed")
      .eq("hardware_id", hardware_id)
      .maybeSingle();

    const isFirstPurchase = !(device?.is_first_purchase_claimed ?? false);
    const bonusMonths = isFirstPurchase ? Math.min(3, months >= 6 ? 3 : 1) : 0;
    const amountVnd = PLAN_PRICES_VND[months];
    const orderCode = `AC${Date.now().toString().slice(-8)}`;

    await supabase.from("devices").upsert({
      hardware_id,
      last_seen_at: new Date().toISOString(),
    });

    await supabase.from("subscriptions").insert({
      hardware_id,
      status: "EXPIRED",
      plan_months: months + bonusMonths,
      order_code: orderCode,
      amount_vnd: amountVnd,
      expires_at: new Date().toISOString(),
    });

    const bankId = Deno.env.get("VIETQR_BANK_ID") ?? "MB";
    const accountNo = Deno.env.get("VIETQR_ACCOUNT_NO") ?? "PLACEHOLDER_BANK_ACCOUNT";
    const qrUrl =
      `https://img.vietqr.io/image/${bankId}-${accountNo}-compact2.png?amount=${amountVnd}&addInfo=${orderCode}`;

    return Response.json({
      qrUrl,
      orderCode,
      amountVnd,
      months,
      bonusMonths,
    });
  } catch (err) {
    return Response.json({ error: String(err) }, { status: 500 });
  }
});
