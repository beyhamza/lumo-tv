"use client";

import { useActionState } from "react";
import { useFormStatus } from "react-dom";
import { acceptTerms, type TermsFormState } from "@/actions/terms";
import { Button } from "@/components/ui/button";

/**
 * The invitation to accept the terms of use (ADR 0016).
 *
 * A banner and nothing more: it covers nothing and everything around it keeps
 * working. A client component only so that a refusal can be said in place, since
 * the page underneath may be a player. Its strings arrive as props, because the
 * zone's provider carries `AppError` and nothing else.
 */
export function TermsBanner({
  versionId,
  termsHref,
  labels,
}: {
  versionId: string;
  termsHref: string;
  labels: { region: string; message: string; read: string; accept: string; pending: string };
}) {
  const [state, formAction] = useActionState<TermsFormState, FormData>(acceptTerms, {});

  return (
    <section
      aria-label={labels.region}
      className="border-border bg-card mb-6 flex flex-wrap items-center gap-x-5 gap-y-3 rounded-2xl border px-5 py-4"
    >
      <p className="min-w-[16rem] flex-1 text-sm">{labels.message}</p>
      <a
        href={termsHref}
        target="_blank"
        rel="noopener"
        className="text-sm underline underline-offset-4"
      >
        {labels.read}
      </a>
      <form action={formAction}>
        <input type="hidden" name="version_id" value={versionId} />
        <AcceptButton label={labels.accept} pendingLabel={labels.pending} />
      </form>
      {state.error ? (
        <p role="alert" className="text-destructive w-full text-sm">
          {state.error}
        </p>
      ) : null}
    </section>
  );
}

function AcceptButton({ label, pendingLabel }: { label: string; pendingLabel: string }) {
  const { pending } = useFormStatus();

  return (
    <Button type="submit" disabled={pending}>
      {pending ? pendingLabel : label}
    </Button>
  );
}
