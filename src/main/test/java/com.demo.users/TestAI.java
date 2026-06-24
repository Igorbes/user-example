package com.demo.users;

import com.demo.users.dao.UserDao;
import com.demo.users.om.Account;
import com.demo.users.om.User;
import com.demo.users.om.other.FilterUserRequest;
import com.demo.users.service.AccountService;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.junit4.SpringRunner;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@SpringBootTest(properties = {
        "app.deposit.percent=15",
        "app.deposit.max=250",
        "app.deposit=0 0 0 * * *"
})
@RunWith(SpringRunner.class)
@Import(TestConfig.class)
public class TestAI {

    @Autowired
    private AccountService accountService;

    @Autowired
    private UserDao userDao;

    @Before
    public void setUp() throws Exception {
        clearAccountServiceInitialCache();
    }

    @Test
    public void testDepositIncreasesAccountBalances() {
        List<User> usersBefore = userDao.filter(FilterUserRequest.builder().build()).getUsers();

        Account firstBefore = usersBefore.get(0).getAccount();
        Account secondBefore = usersBefore.get(1).getAccount();

        accountService.deposit();

        List<User> usersAfter = userDao.filter(FilterUserRequest.builder().build()).getUsers();

        Account firstAfter = findAccountByUserId(usersAfter, firstBefore.getUserId());
        Account secondAfter = findAccountByUserId(usersAfter, secondBefore.getUserId());

        Assert.assertEquals(
                firstBefore.getBalance().multiply(new BigDecimal("1.15")).longValue(),
                firstAfter.getBalance().longValue()
        );

        Assert.assertEquals(
                secondBefore.getBalance().multiply(new BigDecimal("1.15")).longValue(),
                secondAfter.getBalance().longValue()
        );
    }

    @Test
    public void testDepositDoesNotIncreaseBalanceAboveConfiguredMaxFromInitialBalance() {
        List<User> usersBefore = userDao.filter(FilterUserRequest.builder().build()).getUsers();

        Account accountBefore = usersBefore.get(0).getAccount();
        BigDecimal maxAllowedBalance = accountBefore.getBalance().multiply(new BigDecimal("2.50"));

        for (int i = 0; i < 20; i++) {
            accountService.deposit();
        }

        List<User> usersAfter = userDao.filter(FilterUserRequest.builder().build()).getUsers();

        Account accountAfter = findAccountByUserId(usersAfter, accountBefore.getUserId());

        Assert.assertTrue(
                accountAfter.getBalance().compareTo(maxAllowedBalance) <= 0
        );
    }

    @Test
    public void testSecondDepositUsesInitialBalanceLimit() {
        List<User> usersBefore = userDao.filter(FilterUserRequest.builder().build()).getUsers();

        Account accountBefore = usersBefore.get(0).getAccount();
        BigDecimal maxAllowedBalance = accountBefore.getBalance().multiply(new BigDecimal("2.50"));

        accountService.deposit();
        accountService.deposit();

        List<User> usersAfter = userDao.filter(FilterUserRequest.builder().build()).getUsers();

        Account accountAfter = findAccountByUserId(usersAfter, accountBefore.getUserId());

        Assert.assertTrue(
                accountAfter.getBalance().compareTo(maxAllowedBalance) <= 0
        );

        Assert.assertTrue(
                accountAfter.getBalance().compareTo(accountBefore.getBalance()) > 0
        );
    }

    private Account findAccountByUserId(List<User> users, Long userId) {
        for (User user : users) {
            if (user.getAccount() != null && userId.equals(user.getAccount().getUserId())) {
                return user.getAccount();
            }
        }

        throw new AssertionError("Account not found for userId=" + userId);
    }

    @SuppressWarnings("unchecked")
    private void clearAccountServiceInitialCache() throws Exception {
        Field initialField = accountService.getClass().getDeclaredField("initial");
        initialField.setAccessible(true);

        Map<Long, BigDecimal> initial = (Map<Long, BigDecimal>) initialField.get(null);
        initial.clear();
    }
}