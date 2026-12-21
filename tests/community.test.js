// Node 18+. Use only with a dedicated test user and two disposable communities.
// The open community is left at the end. The moderated request remains pending.
const assert = require('node:assert/strict');

async function run() {
  const { SP_LOGIN, SP_PASSWORD, SP_OPEN, SP_MODERATED, SP_CHARTER } = process.env;
  assert(SP_LOGIN && SP_PASSWORD && /^community\d+$/.test(SP_OPEN) &&
    /^community\d+$/.test(SP_MODERATED) && SP_OPEN !== SP_MODERATED);
  const api = 'http://127.0.0.1:' + Number(process.env.SP_PORT || 18000) + '/silverpeas/services/';
  const path = id => 'mobile/community/' + id;
  const headers = { 'Content-Type': 'application/json' };
  async function request(url, expected, body) {
    const response = await fetch(api + url, {
      method: body === undefined ? 'GET' : 'POST',
      headers, redirect: 'error', body: JSON.stringify(body)
    });
    assert.equal(response.status, expected, url + ' returned ' + response.status);
    return response;
  }

  await request(path(SP_OPEN), 401);
  const auth = await fetch(api + 'authentication', {
    method: 'POST', redirect: 'error',
    headers: { ...headers, Authorization: 'Basic ' +
      Buffer.from(SP_LOGIN + '@domain0:' + SP_PASSWORD).toString('base64') }
  });
  assert.equal(auth.status, 200);
  const session = auth.headers.get('X-Silverpeas-Session');
  assert(session);
  headers['X-Silverpeas-Session'] = session;
  const details = async id => (await request(path(id), 200)).json();
  const open = await details(SP_OPEN);
  assert.equal(open.status, 'NONE');
  assert.equal(open.charter || '', SP_CHARTER || '');
  const home = await (await request('mobile/navigation/homepage/' + open.spaceId + '/1/', 200)).json();
  assert.equal(home.communityId, SP_OPEN);
  assert(!home.spacesAndApps.some(item => item.id === SP_OPEN));
  if (open.charter) await request(path(SP_OPEN) + '/join', 400, {});
  await request(path(SP_OPEN) + '/join', 204, { charter: SP_CHARTER });
  try {
    assert.equal((await details(SP_OPEN)).status, 'COMMITTED');
    await request(path(SP_OPEN) + '/leave', 400, { reason: -1 });
    assert.equal((await details(SP_OPEN)).status, 'COMMITTED');
  } finally {
    await request(path(SP_OPEN) + '/leave', 204,
      { reason: 0, message: 'Test SPMobile', contactInFuture: false });
  }
  assert.equal((await details(SP_OPEN)).status, 'NONE');
  await request(path(SP_OPEN) + '/leave', 403, { reason: 0 });
  for (let i = 0; i < 2; i++) {
    await request(path(SP_MODERATED) + '/join', 204, {});
    assert.equal((await details(SP_MODERATED)).status, 'PENDING');
  }
  console.log('Community integration tests passed');
}

run().catch(error => { console.error(error); process.exitCode = 1; });
