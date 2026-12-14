import { api } from '../api/client.js'
import { blankToNull } from '../utils/format.js'
import EntityForm from './EntityForm.jsx'
import { Modal } from './ui.jsx'

const FIELDS = [
  { name: 'fullName', label: 'পুরো নাম (বাংলা)', required: true },
  { name: 'fullNameEn', label: 'ইংরেজি নাম (ঐচ্ছিক)' },
  { name: 'phone', label: 'প্রাইমারি মোবাইল নম্বর', hint: 'যেমন: 01712345678', required: true },
  { name: 'altPhone', label: 'বিকল্প মোবাইল (ঐচ্ছিক)' },
  { name: 'nid', label: 'এনআইডি (NID) নম্বর (ঐচ্ছিক)' },
  { name: 'occupation', label: 'পেশা (ঐচ্ছিক)' },
  { name: 'email', label: 'ইমেইল (ঐচ্ছিক)', type: 'email' },
  { name: 'address', label: 'বর্তমান ঠিকানা (ঐচ্ছিক)' },
  { name: 'permanentAddress', label: 'স্থায়ী ঠিকানা (ঐচ্ছিক)' },
]

export default function GuardianFormModal({ guardian, onSaved, onClose }) {
  async function save(values) {
    const body = blankToNull(values)
    const saved = guardian
      ? await api(`/api/guardians/${guardian.id}`, { method: 'PUT', body })
      : await api('/api/guardians', { method: 'POST', body })
    onSaved(saved)
  }

  return (
    <Modal title={guardian ? 'অভিভাবকের তথ্য সম্পাদনা' : 'নতুন অভিভাবক'} onClose={onClose}>
      <EntityForm
        fields={FIELDS}
        initial={guardian}
        submitLabel="সংরক্ষণ করুন"
        onSubmit={save}
        onCancel={onClose}
      />
    </Modal>
  )
}
