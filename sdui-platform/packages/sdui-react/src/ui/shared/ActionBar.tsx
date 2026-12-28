import type { ActionDef } from '../../schema/types';
import { useForm } from '../../form/FormContext';
import { useI18n } from '../../i18n/I18nProvider';
import { useRuntime } from '../../runtime/RuntimeContext';
import { evalRule } from '../../rules/ruleEngine';
import { Button } from './Button';

export function ActionBar({ actions, primaryId }: { actions: ActionDef[]; primaryId?: string }) {
  const form = useForm();
  const { t } = useI18n();
  const rt = useRuntime();
  return (
    <div className="sdui-actions">
      {actions.filter((a) => evalRule(a.visibleWhen, form.values, true)).map((a) => {
        const isPrimary = a.id === primaryId;
        return (
          <Button key={a.id}
            type={isPrimary ? 'submit' : 'button'}
            variant={a.variant ?? (a.type === 'SUBMIT' ? 'primary' : 'secondary')}
            disabled={!evalRule(a.enabledWhen, form.values, true) || form.submitting}
            loading={isPrimary && form.submitting}
            onClick={isPrimary ? undefined : () => void rt.dispatch(a)}
            data-testid={`action-${a.id}`}>
            {t(a.label ?? { key: `action.${a.type.toLowerCase()}`, default: a.type })}
          </Button>
        );
      })}
    </div>
  );
}
