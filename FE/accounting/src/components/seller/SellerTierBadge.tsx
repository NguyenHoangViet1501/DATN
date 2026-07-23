import { Award, Crown, Shield, Star, Zap } from "lucide-react";
import { Badge, type BadgeVariant } from "@/components/ui/Badge";

export const TIER_CONFIG: Record<
  number,
  { label: string; variant: BadgeVariant; icon: React.ReactNode }
> = {
  0: { label: "Starter", variant: "starter", icon: <Shield className="h-3 w-3" /> },
  1: { label: "Bronze", variant: "bronze", icon: <Award className="h-3 w-3" /> },
  2: { label: "Silver", variant: "silver", icon: <Award className="h-3 w-3" /> },
  3: { label: "Gold", variant: "gold", icon: <Star className="h-3 w-3 text-yellow-600" /> },
  4: { label: "Platinum", variant: "platinum", icon: <Zap className="h-3 w-3 text-cyan-600" /> },
  5: { label: "Diamond", variant: "diamond", icon: <Crown className="h-3 w-3 text-indigo-600" /> },
  6: { label: "Tier 6", variant: "tier6", icon: <Crown className="h-3 w-3 text-emerald-600" /> },
};

interface SellerTierBadgeProps {
  tier: number;
}

export function SellerTierBadge({ tier }: SellerTierBadgeProps) {
  const config = TIER_CONFIG[tier] ?? {
    label: `Tier ${tier}`,
    variant: "neutral" as BadgeVariant,
    icon: null,
  };

  return (
    <Badge variant={config.variant} icon={config.icon}>
      {config.label}
    </Badge>
  );
}
