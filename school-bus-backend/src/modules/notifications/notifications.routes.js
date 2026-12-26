import { linkedChild } from '../../shared/authorization.js';

// Recipient parameters are internal SQL placeholders. Never accept them from a request.
function scope(actor,recipient){
  const own='notifications.recipient_user_id='+recipient;
  if(actor.role!=='parent')return own;
  const linked=linkedChild.replace('$1','notifications.recipient_user_id').replace('$2','notifications.student_id');
  return own+' AND (notifications.student_id IS NULL OR EXISTS (SELECT 1 FROM parent_student_links link WHERE '+linked+'))';
}
export async function inbox(client,actor,summary=false){
  const fields=summary?'id,student_id,read_at':'*';
  return (await client.query(`SELECT ${fields} FROM notifications WHERE ${scope(actor,'$1')}
    ORDER BY created_at DESC,id LIMIT 100`,[actor.userId])).rows;
}
export function registerNotifications({ fail, id, route, scoped }) {
  route('get','/notifications',request=>scoped(request,client=>inbox(client,request.actor)));
  route('patch','/notifications/:id/read',request=>{
    id(request.params.id,'notification id');
    return scoped(request,async client=>{
      const row=(await client.query(`UPDATE notifications SET read_at=coalesce(read_at,now())
        WHERE id=$1 AND ${scope(request.actor,'$2')} RETURNING *`,[request.params.id,request.actor.userId])).rows[0];
      if(!row)throw fail(404,'NOT_FOUND','Notification not found');
      return row;
    });
  });
}
