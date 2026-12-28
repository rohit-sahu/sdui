import { registerComponents } from './registry';
import { TextInput } from '../ui/inputs/TextInput';
import { TextArea } from '../ui/inputs/TextArea';
import { OtpInput } from '../ui/inputs/OtpInput';
import { SelectInput } from '../ui/inputs/SelectInput';
import { Checkbox, CheckboxGroup, RadioGroup, Toggle } from '../ui/inputs/choices';
import { Slider } from '../ui/inputs/Slider';
import { DateInput } from '../ui/inputs/DateInput';
import { FileUpload } from '../ui/inputs/FileUpload';
import { HiddenField } from '../ui/inputs/HiddenField';
import { AlertBlock, Divider, Heading, ImageBlock, Paragraph, RichText, SummaryBlock } from '../ui/display';
import { Accordion, GridLayout, Repeater, Section, Tabs } from '../ui/layout';

export function registerDefaultComponents() {
  registerComponents({
    text: TextInput, email: TextInput, password: TextInput, phone: TextInput,
    number: TextInput, currency: TextInput, masked: TextInput,
    textarea: TextArea, otp: OtpInput,
    dropdown: SelectInput, multiselect: SelectInput,
    radio: RadioGroup, checkbox: Checkbox, checkboxGroup: CheckboxGroup, toggle: Toggle, slider: Slider,
    date: DateInput, time: DateInput, datetime: DateInput,
    file: FileUpload, hidden: HiddenField,
    heading: Heading, paragraph: Paragraph, richText: RichText, alert: AlertBlock,
    divider: Divider, image: ImageBlock, summary: SummaryBlock,
    section: Section, card: Section, grid: GridLayout, tabs: Tabs, accordion: Accordion, repeater: Repeater,
  });
}
